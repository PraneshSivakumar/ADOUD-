package com.adoud.s3.virtual;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * Embedded Virtual LocalStack S3 server (port 4566) for cloud/Render deployments
 * where Docker LocalStack is unavailable. Speaks AWS S3 REST XML so the real
 * AWS SDK v2 S3Client verifies credentials and audits virtual buckets.
 */
@Component
@ConditionalOnProperty(name = "adoud.virtual-localstack.enabled", havingValue = "true")
public class EmbeddedVirtualLocalStackServer {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedVirtualLocalStackServer.class);
    private static final String NS = "http://s3.amazonaws.com/doc/2006-03-01/";

    @Value("${adoud.virtual-localstack.port:4566}")
    private int port;

    private HttpServer server;
    private final Map<String, VirtualBucket> buckets = new LinkedHashMap<>();

    public EmbeddedVirtualLocalStackServer() {
        seedBuckets();
    }

    @PostConstruct
    public void start() {
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
            server.createContext("/", this::handleRequest);
            server.setExecutor(Executors.newFixedThreadPool(4));
            server.start();
            log.info("Embedded Virtual LocalStack S3 server started on http://127.0.0.1:{}", port);
        } catch (IOException ex) {
            log.warn("Could not bind Embedded Virtual LocalStack on port {} (may already be running): {}",
                port, ex.getMessage());
        }
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.stop(0);
            log.info("Embedded Virtual LocalStack S3 server stopped.");
        }
    }

    private void handleRequest(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getRawQuery();
        Map<String, String> params = parseQuery(query);

        if ("HEAD".equalsIgnoreCase(method)) {
            sendResponse(ex, 200, "application/xml", "");
            return;
        }

        // ListBuckets: GET /
        if ("/".equals(path) || path.isEmpty()) {
            StringBuilder xml = new StringBuilder();
            xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
            xml.append("<ListAllMyBucketsResult xmlns=\"").append(NS).append("\">");
            xml.append("<Owner><ID>virt-owner-01</ID><DisplayName>virt-adoud-01</DisplayName></Owner>");
            xml.append("<Buckets>");
            for (VirtualBucket b : buckets.values()) {
                xml.append("<Bucket><Name>").append(b.name).append("</Name>")
                   .append("<CreationDate>").append(b.creationDate).append("</CreationDate></Bucket>");
            }
            xml.append("</Buckets></ListAllMyBucketsResult>");
            sendResponse(ex, 200, "application/xml", xml.toString());
            return;
        }

        String bucketName = path.replaceAll("^/+", "").split("/", 2)[0];

        if ("PUT".equalsIgnoreCase(method) && params.isEmpty() && !path.replaceAll("^/+", "").contains("/")) {
            buckets.computeIfAbsent(bucketName, n -> new VirtualBucket(
                n, java.time.Instant.now().toString(), "us-east-1",
                false, false, null, false, false, null, null
            ));
            sendResponse(ex, 200, "application/xml", "");
            return;
        }

        VirtualBucket b = buckets.get(bucketName);
        if (b == null) {
            sendError(ex, 404, "NoSuchBucket", "The specified bucket does not exist");
            return;
        }

        if ("DELETE".equalsIgnoreCase(method) && params.isEmpty() && !path.replaceAll("^/+", "").contains("/")) {
            buckets.remove(bucketName);
            sendResponse(ex, 204, "application/xml", "");
            return;
        }

        if ("PUT".equalsIgnoreCase(method)) {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (params.containsKey("publicAccessBlock")) {
                b.hasPab = true;
                b.blockPublic = body.toLowerCase(Locale.ROOT).contains("true");
                sendResponse(ex, 200, "application/xml", "");
                return;
            }
            if (params.containsKey("policy")) {
                b.policyJson = body.isBlank() ? null : body;
                sendResponse(ex, 204, "application/xml", "");
                return;
            }
            if (params.containsKey("acl")) {
                String canned = String.valueOf(ex.getRequestHeaders().getFirst("x-amz-acl")).toLowerCase(Locale.ROOT);
                b.publicAcl = canned.contains("public");
                sendResponse(ex, 200, "application/xml", "");
                return;
            }
            if (params.containsKey("encryption")) {
                b.encrypted = true;
                sendResponse(ex, 200, "application/xml", "");
                return;
            }
            if (params.containsKey("versioning")) {
                b.versioning = body.contains("Enabled") ? "Enabled" : "Suspended";
                sendResponse(ex, 200, "application/xml", "");
                return;
            }
            if (params.containsKey("logging")) {
                b.loggingTarget = body.contains("<TargetBucket>") ? bucketName : null;
                sendResponse(ex, 200, "application/xml", "");
                return;
            }
        }

        if ("DELETE".equalsIgnoreCase(method)) {
            if (params.containsKey("publicAccessBlock")) { b.hasPab = false; b.blockPublic = false; sendResponse(ex, 204, "application/xml", ""); return; }
            if (params.containsKey("policy")) { b.policyJson = null; sendResponse(ex, 204, "application/xml", ""); return; }
            if (params.containsKey("encryption")) { b.encrypted = false; sendResponse(ex, 204, "application/xml", ""); return; }
            if (params.containsKey("logging")) { b.loggingTarget = null; sendResponse(ex, 204, "application/xml", ""); return; }
        }

        if (params.containsKey("location")) {
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><LocationConstraint xmlns=\"" + NS + "\">"
                    + ("us-east-1".equals(b.region) ? "" : b.region) + "</LocationConstraint>");
            return;
        }

        if (params.containsKey("publicAccessBlock")) {
            if (!b.hasPab) {
                sendError(ex, 404, "NoSuchPublicAccessBlockConfiguration", "The public access block configuration was not found");
                return;
            }
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><PublicAccessBlockConfiguration xmlns=\"" + NS + "\">"
                    + "<BlockPublicAcls>" + b.blockPublic + "</BlockPublicAcls>"
                    + "<IgnorePublicAcls>" + b.blockPublic + "</IgnorePublicAcls>"
                    + "<BlockPublicPolicy>" + b.blockPublic + "</BlockPublicPolicy>"
                    + "<RestrictPublicBuckets>" + b.blockPublic + "</RestrictPublicBuckets>"
                    + "</PublicAccessBlockConfiguration>");
            return;
        }

        if (params.containsKey("policy")) {
            if (b.policyJson == null) {
                sendError(ex, 404, "NoSuchBucketPolicy", "The bucket policy does not exist");
                return;
            }
            sendResponse(ex, 200, "application/json", b.policyJson);
            return;
        }

        if (params.containsKey("acl")) {
            String grants = b.publicAcl
                ? "<Grant><Grantee xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:type=\"Group\">"
                    + "<URI>http://acs.amazonaws.com/groups/global/AllUsers</URI></Grantee><Permission>READ</Permission></Grant>"
                : "<Grant><Grantee xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:type=\"CanonicalUser\">"
                    + "<ID>virt-owner-01</ID><DisplayName>virt-adoud-01</DisplayName></Grantee><Permission>FULL_CONTROL</Permission></Grant>";
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><AccessControlPolicy xmlns=\"" + NS + "\">"
                    + "<Owner><ID>virt-owner-01</ID><DisplayName>virt-adoud-01</DisplayName></Owner>"
                    + "<AccessControlList>" + grants + "</AccessControlList></AccessControlPolicy>");
            return;
        }

        if (params.containsKey("encryption")) {
            if (!b.encrypted) {
                sendError(ex, 404, "ServerSideEncryptionConfigurationNotFoundError", "The server side encryption configuration was not found");
                return;
            }
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><ServerSideEncryptionConfiguration xmlns=\"" + NS + "\">"
                    + "<Rule><ApplyServerSideEncryptionByDefault><SSEAlgorithm>AES256</SSEAlgorithm></ApplyServerSideEncryptionByDefault>"
                    + "<BucketKeyEnabled>true</BucketKeyEnabled></Rule></ServerSideEncryptionConfiguration>");
            return;
        }

        if (params.containsKey("versioning")) {
            String statusXml = b.versioning != null ? "<Status>" + b.versioning + "</Status>" : "";
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><VersioningConfiguration xmlns=\"" + NS + "\">"
                    + statusXml + "</VersioningConfiguration>");
            return;
        }

        if (params.containsKey("logging")) {
            String enabledXml = b.loggingTarget != null
                ? "<LoggingEnabled><TargetBucket>" + b.loggingTarget + "</TargetBucket><TargetPrefix>" + b.name + "/</TargetPrefix></LoggingEnabled>"
                : "";
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><BucketLoggingStatus xmlns=\"" + NS + "\">"
                    + enabledXml + "</BucketLoggingStatus>");
            return;
        }

        if (params.containsKey("ownershipControls")) {
            sendResponse(ex, 200, "application/xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?><OwnershipControls xmlns=\"" + NS + "\">"
                    + "<Rule><ObjectOwnership>" + (b.publicAcl ? "ObjectWriter" : "BucketOwnerEnforced")
                    + "</ObjectOwnership></Rule></OwnershipControls>");
            return;
        }

        sendResponse(ex, 200, "application/xml",
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><ListBucketResult xmlns=\"" + NS + "\"><Name>" + b.name + "</Name></ListBucketResult>");
    }

    private void sendResponse(HttpExchange ex, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange ex, int status, String code, String message) throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Error><Code>" + code + "</Code><Message>" + message + "</Message></Error>";
        sendResponse(ex, status, "application/xml", xml);
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx >= 0) {
                map.put(pair.substring(0, idx), pair.substring(idx + 1));
            } else {
                map.put(pair, "");
            }
        }
        return map;
    }

    private void seedBuckets() {
        buckets.put("adoud-prod-secure-vault", new VirtualBucket(
            "adoud-prod-secure-vault", "2026-09-15T10:00:00.000Z", "us-east-1",
            true, true,
            "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"DenyInsecureTransport\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":[\"arn:aws:s3:::adoud-prod-secure-vault/*\"],\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}",
            false, true, "Enabled", "adoud-central-access-logs"
        ));
        buckets.put("adoud-central-access-logs", new VirtualBucket(
            "adoud-central-access-logs", "2026-08-01T08:30:00.000Z", "us-east-1",
            true, true, null, false, true, "Enabled", "adoud-central-access-logs"
        ));
        buckets.put("adoud-public-web-assets", new VirtualBucket(
            "adoud-public-web-assets", "2026-10-12T14:20:00.000Z", "us-east-1",
            true, false,
            "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicReadAndWriteRisk\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":[\"s3:GetObject\",\"s3:PutObject\"],\"Resource\":\"arn:aws:s3:::adoud-public-web-assets/*\"}]}",
            true, false, "Suspended", null
        ));
        buckets.put("adoud-customer-invoices", new VirtualBucket(
            "adoud-customer-invoices", "2026-11-01T09:15:00.000Z", "us-east-1",
            false, false, null, false, false, null, null
        ));
        buckets.put("adoud-analytics-staging", new VirtualBucket(
            "adoud-analytics-staging", "2026-11-20T16:45:00.000Z", "us-east-1",
            true, true, null, false, true, null, null
        ));
    }

    private static final class VirtualBucket {
        final String name;
        final String creationDate;
        final String region;
        volatile boolean hasPab;
        volatile boolean blockPublic;
        volatile String policyJson;
        volatile boolean publicAcl;
        volatile boolean encrypted;
        volatile String versioning;
        volatile String loggingTarget;

        VirtualBucket(String name, String creationDate, String region, boolean hasPab, boolean blockPublic,
                      String policyJson, boolean publicAcl, boolean encrypted, String versioning, String loggingTarget) {
            this.name = name;
            this.creationDate = creationDate;
            this.region = region;
            this.hasPab = hasPab;
            this.blockPublic = blockPublic;
            this.policyJson = policyJson;
            this.publicAcl = publicAcl;
            this.encrypted = encrypted;
            this.versioning = versioning;
            this.loggingTarget = loggingTarget;
        }
    }
}
