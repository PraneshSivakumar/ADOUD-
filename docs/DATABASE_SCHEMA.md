# ADOUD — Database Schema Reference

See:
- [backend/src/main/resources/db/schema.sql](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/db/schema.sql)
- [backend/src/main/resources/db/supabase_schema.sql](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/db/supabase_schema.sql)

## Core Tables
1. `environments` — Tracks `env-localstack` and `env-aws` connection status, region, endpoint, and active flag.
2. `cloud_resources` — Environment-isolated resources across modules (`UNIQUE (environment_id, module_name, resource_id)`).
3. `s3_buckets` — Detailed S3 configuration snapshots (`UNIQUE (environment_id, bucket_name)`).
4. `s3_security_findings` — Detailed S3 rule findings (`UNIQUE (environment_id, bucket_name, rule_id)`).
5. `security_findings` — Cross-service findings feed.
6. `s3_scan_history` — Persisted scan runs scoped by `environment_id`.
7. `module_status` — Health/resource/finding snapshots per `(environment_id, module_name)`.
8. `security_recommendations` — Shared rule recommendations catalog.
9. `audit_logs` — Audit trail of scans, logins, connection tests, and environment switches.
