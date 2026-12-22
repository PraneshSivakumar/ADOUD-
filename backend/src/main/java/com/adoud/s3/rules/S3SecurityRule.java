package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;

public interface S3SecurityRule {
    String getRuleId();
    String getCheckCategory();
    RuleEvaluationResult evaluate(BucketInspectionResult inspection);
}
