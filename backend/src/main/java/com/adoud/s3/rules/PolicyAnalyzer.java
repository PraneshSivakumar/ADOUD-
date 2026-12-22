package com.adoud.s3.rules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Context-aware analyzer for S3 bucket policies.
 * Does NOT blindly flag every wildcard; evaluates Effect (ignores Deny),
 * Principal scope, Action breadth, and presence of restrictive Condition blocks.
 */
@Component
public class PolicyAnalyzer {

    private static final Set<String> RESTRICTIVE_CONDITION_KEYS = Set.of(
        "aws:sourceip",
        "aws:sourcevpc",
        "aws:sourcevpce",
        "aws:sourcearn",
        "aws:sourceaccount",
        "aws:principalorgid",
        "aws:principalarn",
        "aws:referer",
        "aws:vpcSourceIp".toLowerCase(Locale.ROOT)
    );

    private static final Set<String> WRITE_OR_ADMIN_ACTION_PREFIXES = Set.of(
        "s3:put", "s3:delete", "s3:bypass", "s3:replicate", "s3:restore", "s3:abort"
    );

    private final ObjectMapper objectMapper;

    public PolicyAnalyzer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record PolicyIssue(
        String sid,
        String category,     // UNRESTRICTED_PUBLIC_WRITE | UNRESTRICTED_PUBLIC_READ | CONDITIONAL_PUBLIC | OVERLY_BROAD_ACTION
        Severity severity,
        String evidence
    ) {}

    public record PolicyAnalysisResult(
        boolean parseSucceeded,
        String parseError,
        List<PolicyIssue> issues,
        int statementCount
    ) {}

    public PolicyAnalysisResult analyze(String policyJson) {
        if (policyJson == null || policyJson.isBlank()) {
            return new PolicyAnalysisResult(true, null, List.of(), 0);
        }

        try {
            JsonNode root = objectMapper.readTree(policyJson);
            JsonNode statementsNode = root.get("Statement");
            if (statementsNode == null) {
                return new PolicyAnalysisResult(true, null, List.of(), 0);
            }

            List<JsonNode> statements = new ArrayList<>();
            if (statementsNode.isArray()) {
                statementsNode.forEach(statements::add);
            } else if (statementsNode.isObject()) {
                statements.add(statementsNode);
            }

            List<PolicyIssue> issues = new ArrayList<>();
            int index = 0;
            for (JsonNode stmt : statements) {
                index++;
                String sid = stmt.hasNonNull("Sid") ? stmt.get("Sid").asText() : "Statement#" + index;
                String effect = stmt.hasNonNull("Effect") ? stmt.get("Effect").asText() : "";

                // Deny statements are protective controls (e.g., Enforce TLS) — never flag them as exposure.
                if (!"Allow".equalsIgnoreCase(effect)) {
                    continue;
                }

                boolean wildcardPrincipal = hasWildcardPrincipal(stmt.get("Principal"));
                boolean hasRestrictiveCondition = hasRestrictiveCondition(stmt.get("Condition"));
                List<String> actions = extractStringList(stmt.get("Action"));
                boolean hasFullWildcardAction = actions.stream().anyMatch(a ->
                    a.equals("*") || a.equalsIgnoreCase("s3:*"));
                boolean hasWriteOrAdminAction = hasFullWildcardAction || actions.stream().anyMatch(a -> {
                    String lower = a.toLowerCase(Locale.ROOT);
                    return WRITE_OR_ADMIN_ACTION_PREFIXES.stream().anyMatch(lower::startsWith);
                });

                if (wildcardPrincipal && !hasRestrictiveCondition) {
                    if (hasWriteOrAdminAction) {
                        issues.add(new PolicyIssue(
                            sid,
                            "UNRESTRICTED_PUBLIC_WRITE",
                            Severity.CRITICAL,
                            "Statement '" + sid + "' allows Principal '*' with write/admin action(s) " + actions + " and no restrictive Condition."
                        ));
                    } else {
                        issues.add(new PolicyIssue(
                            sid,
                            "UNRESTRICTED_PUBLIC_READ",
                            Severity.HIGH,
                            "Statement '" + sid + "' allows Principal '*' with action(s) " + actions + " and no restrictive Condition."
                        ));
                    }
                } else if (wildcardPrincipal && hasRestrictiveCondition) {
                    issues.add(new PolicyIssue(
                        sid,
                        "CONDITIONAL_PUBLIC",
                        Severity.MEDIUM,
                        "Statement '" + sid + "' uses Principal '*' with a Condition block; verify the condition sufficiently restricts access."
                    ));
                } else if (hasFullWildcardAction) {
                    issues.add(new PolicyIssue(
                        sid,
                        "OVERLY_BROAD_ACTION",
                        Severity.MEDIUM,
                        "Statement '" + sid + "' grants wildcard action " + actions + " to Principal " + describePrincipal(stmt.get("Principal")) + ". Apply least privilege."
                    ));
                }
            }

            return new PolicyAnalysisResult(true, null, issues, statements.size());
        } catch (Exception ex) {
            return new PolicyAnalysisResult(false, "Unable to parse bucket policy JSON: " + ex.getMessage(), List.of(), 0);
        }
    }

    private boolean hasWildcardPrincipal(JsonNode principalNode) {
        if (principalNode == null || principalNode.isNull()) {
            return false;
        }
        if (principalNode.isTextual()) {
            return "*".equals(principalNode.asText().trim());
        }
        if (principalNode.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = principalNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String key = entry.getKey();
                if ("AWS".equalsIgnoreCase(key) || "Service".equalsIgnoreCase(key) && false) {
                    // Note: Service principals like cloudtrail.amazonaws.com are evaluated separately
                }
                if ("AWS".equalsIgnoreCase(key)) {
                    for (String val : extractStringList(entry.getValue())) {
                        if ("*".equals(val.trim())) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private boolean hasRestrictiveCondition(JsonNode conditionNode) {
        if (conditionNode == null || !conditionNode.isObject() || conditionNode.isEmpty()) {
            return false;
        }
        Iterator<JsonNode> operators = conditionNode.elements();
        while (operators.hasNext()) {
            JsonNode keysObj = operators.next();
            if (keysObj.isObject()) {
                Iterator<String> keyNames = keysObj.fieldNames();
                while (keyNames.hasNext()) {
                    String key = keyNames.next().toLowerCase(Locale.ROOT);
                    if (RESTRICTIVE_CONDITION_KEYS.contains(key)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private List<String> extractStringList(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node == null || node.isNull()) {
            return result;
        }
        if (node.isTextual()) {
            result.add(node.asText());
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                if (item.isTextual()) {
                    result.add(item.asText());
                }
            }
        }
        return result;
    }

    private String describePrincipal(JsonNode principalNode) {
        if (principalNode == null) return "unspecified";
        return principalNode.toString();
    }
}
