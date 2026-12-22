# ADOUD — Environment Switching & Data Isolation

## How Environment Isolation Works
ADOUD maintains two separate logical environments in the `environments` table:
- `env-localstack` (`environment_type = 'LOCALSTACK'`, default endpoint `http://localhost:4566`)
- `env-aws` (`environment_type = 'AWS'`)

Every persisted resource (`s3_buckets`, `cloud_resources`), security finding (`s3_security_findings`, `security_findings`), and scan run (`s3_scan_history`) carries an `environment_id` column and environment-scoped unique constraints:
- `s3_buckets`: `UNIQUE (environment_id, bucket_name)`
- `s3_security_findings`: `UNIQUE (environment_id, bucket_name, rule_id)`
- `cloud_resources`: `UNIQUE (environment_id, module_name, resource_id)`

## Switching Environments
Use the **Active Environment** dropdown in the ADOUD dashboard header (`PUT /api/environments/active`):
1. Updates `is_active` in `environments`.
2. Reconfigures `DynamicS3ClientManager` (`LOCALSTACK` endpoint override vs `AWS_LIVE` default endpoint).
3. Refreshes all dashboard KPIs, module statuses, resources, findings, and scan history strictly for the active `environment_id`.
