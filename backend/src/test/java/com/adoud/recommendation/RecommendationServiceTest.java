package com.adoud.recommendation;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationServiceTest {

    private SecurityRecommendationRepository inMemoryRepo(List<SecurityRecommendation> store) {
        return (SecurityRecommendationRepository) Proxy.newProxyInstance(
            SecurityRecommendationRepository.class.getClassLoader(),
            new Class[]{SecurityRecommendationRepository.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "findFirstByModuleNameIgnoreCaseAndResourceIdAndIssueTypeIgnoreCaseAndStatusNot" -> {
                    String mod = (String) args[0];
                    String res = (String) args[1];
                    String type = (String) args[2];
                    String notStatus = (String) args[3];
                    yield store.stream()
                        .filter(r -> mod.equalsIgnoreCase(r.getModuleName())
                            && Objects.equals(res, r.getResourceId())
                            && type.equalsIgnoreCase(r.getIssueType())
                            && !notStatus.equalsIgnoreCase(r.getStatus()))
                        .findFirst();
                }
                case "save" -> {
                    SecurityRecommendation entity = (SecurityRecommendation) args[0];
                    if (entity.getId() == null) {
                        entity.setId((long) (store.size() + 1));
                        entity.onCreate();
                        store.add(entity);
                    } else {
                        entity.onUpdate();
                    }
                    yield entity;
                }
                case "findById" -> {
                    Long id = (Long) args[0];
                    yield store.stream().filter(r -> Objects.equals(r.getId(), id)).findFirst();
                }
                case "findAllByOrderByUpdatedAtDesc" -> new ArrayList<>(store);
                default -> null;
            }
        );
    }

    @Test
    void generatesRecommendationsForAllFiveModules() {
        RecommendationService service = new RecommendationService(inMemoryRepo(new ArrayList<>()));

        SecurityIssue s3 = service.evaluate(new SecurityIssue("S3-1", "S3", "bucket-a", "Public bucket detected", "Public bucket detected", null, Instant.now(), null, null, null));
        assertEquals("HIGH", s3.severity());
        assertTrue(s3.recommendation().contains("Block Public Access"));

        SecurityIssue ec2 = service.evaluate(new SecurityIssue("EC2-1", "EC2", "sg-123", "Insecure security group", "SSH port 22 open to 0.0.0.0/0", null, Instant.now(), null, null, null));
        assertEquals("CRITICAL", ec2.severity());
        assertTrue(ec2.recommendation().contains("Restrict"));

        SecurityIssue iam = service.evaluate(new SecurityIssue("IAM-1", "IAM", "user-1", "Missing MFA", "Console user has no MFA enabled", null, Instant.now(), null, null, null));
        assertEquals("HIGH", iam.severity());
        assertTrue(iam.recommendation().toLowerCase(Locale.ROOT).contains("multi-factor"));

        SecurityIssue ct = service.evaluate(new SecurityIssue("CT-1", "CLOUDTRAIL", "trail-1", "Logging disabled", "CloudTrail logging disabled", null, Instant.now(), null, null, null));
        assertEquals("CRITICAL", ct.severity());
        assertTrue(ct.recommendation().contains("Enable CloudTrail logging"));

        SecurityIssue cw = service.evaluate(new SecurityIssue("CW-1", "CLOUDWATCH", "i-123", "High CPU utilization", "CPU utilization exceeds threshold", null, Instant.now(), null, null, null));
        assertEquals("MEDIUM", cw.severity());
        assertTrue(cw.recommendation().contains("Investigate"));
    }

    @Test
    void handlesUnknownIssueSafelyAndPreventsDuplicateActiveRecords() {
        List<SecurityRecommendation> store = new ArrayList<>();
        RecommendationService service = new RecommendationService(inMemoryRepo(store));

        SecurityRecommendation first = service.evaluateAndPersist(
            new SecurityIssue("UNK-1", "S3", "my-bucket", "Unknown Anomaly", "Unclassified configuration drift", null, Instant.now(), null, null, "OPEN")
        );
        SecurityRecommendation second = service.evaluateAndPersist(
            new SecurityIssue("UNK-2", "S3", "my-bucket", "Unknown Anomaly", "Unclassified configuration drift", null, Instant.now(), null, null, "IN_PROGRESS")
        );

        assertEquals(1, store.size());
        assertEquals(first.getId(), second.getId());
        assertEquals("IN_PROGRESS", second.getStatus());
        assertEquals("MEDIUM", second.getSeverity());
        assertNotNull(second.getRemediationSteps());
    }
}
