-- =====================================================================
-- ADOUD Centralized Supabase PostgreSQL Schema
-- Supports environment-isolated AWS & LocalStack monitoring
-- =====================================================================

CREATE TABLE IF NOT EXISTS environments (
    id BIGSERIAL PRIMARY KEY,
    environment_id VARCHAR(64) NOT NULL UNIQUE,
    environment_name VARCHAR(100) NOT NULL,
    environment_type VARCHAR(20) NOT NULL, -- AWS | LOCALSTACK
    aws_account_id VARCHAR(32),
    aws_region VARCHAR(50) NOT NULL DEFAULT 'us-east-1',
    endpoint_url VARCHAR(255),
    connection_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CONNECTED', -- CONNECTED | NOT_CONNECTED | ERROR
    last_error TEXT,
    is_active BOOLEAN NOT NULL DEFAULT FALSE,
    last_verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_environments_type ON environments(environment_type);
CREATE INDEX IF NOT EXISTS idx_environments_active ON environments(is_active);

CREATE TABLE IF NOT EXISTS cloud_resources (
    id BIGSERIAL PRIMARY KEY,
    environment_id VARCHAR(64) NOT NULL REFERENCES environments(environment_id) ON DELETE CASCADE,
    module_name VARCHAR(30) NOT NULL, -- S3 | EC2 | IAM | CLOUDTRAIL | CLOUDWATCH
    resource_id VARCHAR(255) NOT NULL,
    resource_type VARCHAR(60) NOT NULL,
    resource_name VARCHAR(255) NOT NULL,
    region VARCHAR(50),
    resource_status VARCHAR(40) NOT NULL,
    metadata TEXT,
    last_scanned_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cloud_resources_env_mod_res UNIQUE (environment_id, module_name, resource_id)
);

CREATE INDEX IF NOT EXISTS idx_cloud_resources_env ON cloud_resources(environment_id);
CREATE INDEX IF NOT EXISTS idx_cloud_resources_mod ON cloud_resources(module_name);

CREATE TABLE IF NOT EXISTS module_status (
    id BIGSERIAL PRIMARY KEY,
    environment_id VARCHAR(64) NOT NULL REFERENCES environments(environment_id) ON DELETE CASCADE,
    module_name VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL, -- CONNECTED | NOT_CONNECTED | DEGRADED | ERROR | SIMULATED
    resource_count BIGINT,
    open_finding_count BIGINT,
    last_health_check TIMESTAMP WITH TIME ZONE,
    last_scan_at TIMESTAMP WITH TIME ZONE,
    status_note TEXT,
    CONSTRAINT uk_module_status_env_mod UNIQUE (environment_id, module_name)
);

CREATE TABLE IF NOT EXISTS security_recommendations (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(60),
    module_name VARCHAR(30) NOT NULL,
    resource_id VARCHAR(255),
    issue_type VARCHAR(100),
    title VARCHAR(200) NOT NULL,
    issue_description TEXT,
    severity VARCHAR(20) DEFAULT 'MEDIUM',
    recommendation TEXT NOT NULL,
    remediation_steps TEXT NOT NULL,
    status VARCHAR(20) DEFAULT 'OPEN',
    detected_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Enable Row Level Security (Supabase best practice; backend uses service/postgres role)
ALTER TABLE environments ENABLE ROW LEVEL SECURITY;
ALTER TABLE cloud_resources ENABLE ROW LEVEL SECURITY;
ALTER TABLE module_status ENABLE ROW LEVEL SECURITY;
ALTER TABLE security_recommendations ENABLE ROW LEVEL SECURITY;
