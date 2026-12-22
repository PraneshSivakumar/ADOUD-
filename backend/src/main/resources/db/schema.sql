-- =====================================================================
-- ADOUD PostgreSQL Schema
-- Amazon S3 Security Auditor + Centralized Dashboard
-- Version: 1.0.0
-- Note: Sensitive AWS credentials are NEVER stored in plain text here.
-- =====================================================================

CREATE TABLE IF NOT EXISTS cloud_connections (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    provider VARCHAR(30) NOT NULL DEFAULT 'AWS',
    mode VARCHAR(30) NOT NULL,                 -- localstack | aws | demo
    region VARCHAR(50) NOT NULL,
    endpoint_url VARCHAR(255),                 -- Used only for LocalStack / custom S3 endpoint
    credential_source VARCHAR(100) NOT NULL,   -- ENV_VARS | DEFAULT_CHAIN | NONE_SIMULATED
    status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
    last_verified_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS s3_buckets (
    id BIGSERIAL PRIMARY KEY,
    bucket_name VARCHAR(255) NOT NULL UNIQUE,
    region VARCHAR(50),
    creation_date TIMESTAMP WITH TIME ZONE,
    public_access_status VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    encryption_status VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    encryption_type VARCHAR(60),
    versioning_status VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    logging_status VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    logging_target_bucket VARCHAR(255),
    logging_target_prefix VARCHAR(255),
    security_status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',   -- SECURE | AT_RISK | NEEDS_REVIEW | ERROR
    risk_score INTEGER NOT NULL DEFAULT 0,
    block_public_acls BOOLEAN,
    ignore_public_acls BOOLEAN,
    block_public_policy BOOLEAN,
    restrict_public_buckets BOOLEAN,
    pab_state VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    policy_state VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    policy_json TEXT,
    acl_state VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
    acl_summary_json TEXT,
    ownership_controls VARCHAR(60),
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCALSTACK',    -- AWS | LOCALSTACK | DEMO_SIMULATED
    last_scanned_at TIMESTAMP WITH TIME ZONE,
    last_scan_error TEXT,
    open_findings_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_s3_buckets_security_status ON s3_buckets(security_status);
CREATE INDEX IF NOT EXISTS idx_s3_buckets_data_source ON s3_buckets(data_source);

CREATE TABLE IF NOT EXISTS s3_scan_history (
    id BIGSERIAL PRIMARY KEY,
    scan_code VARCHAR(64) NOT NULL UNIQUE,
    scan_type VARCHAR(30) NOT NULL,            -- FULL | SINGLE_BUCKET | VERIFY_FIX
    target_bucket VARCHAR(255),                -- NULL for FULL scans
    status VARCHAR(30) NOT NULL,               -- RUNNING | COMPLETED | PARTIAL | FAILED
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCALSTACK',
    buckets_scanned INTEGER NOT NULL DEFAULT 0,
    findings_detected INTEGER NOT NULL DEFAULT 0,
    new_findings_count INTEGER NOT NULL DEFAULT 0,
    resolved_findings_count INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT,
    error_message TEXT,
    summary_json TEXT
);

CREATE INDEX IF NOT EXISTS idx_s3_scan_history_started_at ON s3_scan_history(started_at DESC);
CREATE INDEX IF NOT EXISTS idx_s3_scan_history_target_bucket ON s3_scan_history(target_bucket);

CREATE TABLE IF NOT EXISTS s3_security_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_code VARCHAR(64) NOT NULL UNIQUE,
    bucket_name VARCHAR(255) NOT NULL,
    rule_id VARCHAR(60) NOT NULL,
    check_category VARCHAR(40) NOT NULL,       -- PUBLIC_ACCESS | BUCKET_POLICY | ACL | ENCRYPTION | VERSIONING | LOGGING
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(20) NOT NULL,             -- CRITICAL | HIGH | MEDIUM | LOW | INFORMATIONAL
    severity_rule_basis TEXT NOT NULL,
    evidence TEXT NOT NULL,
    risk_explanation TEXT NOT NULL,
    recommendation TEXT NOT NULL,
    remediation_steps TEXT NOT NULL,
    verification_guidance TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN', -- OPEN | RESOLVED
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCALSTACK',
    detected_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_verified_at TIMESTAMP WITH TIME ZONE,
    last_verification_note TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    scan_id BIGINT REFERENCES s3_scan_history(id) ON DELETE SET NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_s3_findings_bucket ON s3_security_findings(bucket_name);
CREATE INDEX IF NOT EXISTS idx_s3_findings_status ON s3_security_findings(status);
CREATE INDEX IF NOT EXISTS idx_s3_findings_severity ON s3_security_findings(severity);
CREATE UNIQUE INDEX IF NOT EXISTS idx_s3_findings_bucket_rule ON s3_security_findings(bucket_name, rule_id);

-- Cross-service unified findings table (ready for EC2, IAM, CloudTrail, CloudWatch)
CREATE TABLE IF NOT EXISTS security_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_code VARCHAR(64) NOT NULL UNIQUE,
    service VARCHAR(30) NOT NULL,              -- S3 | EC2 | IAM | CLOUDTRAIL | CLOUDWATCH
    resource_id VARCHAR(255) NOT NULL,
    title VARCHAR(200) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    data_source VARCHAR(30) NOT NULL DEFAULT 'LOCALSTACK',
    detected_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_verified_at TIMESTAMP WITH TIME ZONE,
    source_finding_ref VARCHAR(64),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_security_findings_service ON security_findings(service);
CREATE INDEX IF NOT EXISTS idx_security_findings_severity ON security_findings(severity);
CREATE INDEX IF NOT EXISTS idx_security_findings_status ON security_findings(status);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor VARCHAR(100) NOT NULL DEFAULT 'system',
    action VARCHAR(80) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(255),
    outcome VARCHAR(30) NOT NULL,              -- SUCCESS | FAILURE
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs(created_at DESC);
