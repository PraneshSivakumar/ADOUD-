package com.adoud.s3.rules;

public record RuleEvaluationResult(
    String ruleId,
    String checkCategory,
    boolean triggered,
    boolean inconclusive,
    String title,
    String description,
    Severity severity,
    String severityRuleBasis,
    String evidence,
    String riskExplanation,
    String recommendation,
    String remediationSteps,
    String verificationGuidance,
    String passNote
) {
    public static RuleEvaluationResult passed(String ruleId, String checkCategory, String passNote) {
        return new RuleEvaluationResult(
            ruleId, checkCategory, false, false,
            null, null, null, null, null, null, null, null, null, passNote
        );
    }

    public static RuleEvaluationResult inconclusive(String ruleId, String checkCategory, String reason) {
        return new RuleEvaluationResult(
            ruleId, checkCategory, false, true,
            null, null, null, null, reason, null, null, null, null, reason
        );
    }

    public static RuleEvaluationResult finding(
        String ruleId,
        String checkCategory,
        String title,
        String description,
        Severity severity,
        String severityRuleBasis,
        String evidence,
        String riskExplanation,
        String recommendation,
        String remediationSteps,
        String verificationGuidance
    ) {
        return new RuleEvaluationResult(
            ruleId, checkCategory, true, false,
            title, description, severity, severityRuleBasis, evidence,
            riskExplanation, recommendation, remediationSteps, verificationGuidance, null
        );
    }
}
