# ADOUD — REST API Reference

Base URL (local dev): `http://localhost:8080/api`

All endpoints return a consistent `ApiResponse<T>` envelope:

```json
{
  "success": true,
  "code": "OK",
  "message": "Success",
  "data": {},
  "timestamp": "2026-12-19T07:30:00Z"
}
```

---

## S3 Security Auditor Endpoints

### 1. `GET /api/s3/overview`
Returns S3 summary metrics: total buckets, secure buckets, potentially public buckets, encryption issues, versioning disabled, logging disabled, open/resolved findings, latest scan time, data source mode, and connection status.

### 2. `GET /api/s3/buckets`
Paginated, searchable, filterable, sortable bucket list.

Query parameters:
- `search` (substring match on bucket name)
- `securityStatus`: `ALL | SECURE | AT_RISK | NEEDS_REVIEW`
- `encryptionStatus`: `ALL | ENABLED | NOT_CONFIGURED`
- `versioningStatus`: `ALL | Enabled | Suspended | NOT_CONFIGURED`
- `loggingStatus`: `ALL | ENABLED | NOT_CONFIGURED`
- `sortBy`: `bucketName | region | creationDate | securityStatus | riskScore | openFindingsCount | lastScannedAt`
- `sortDir`: `asc | desc`
- `page` (0-indexed), `size` (1–100)

### 3. `GET /api/s3/buckets/{bucketName}` & `GET /api/s3/buckets/{bucketName}/security`
Returns full bucket configuration snapshot, all findings for that bucket, and the 20 most recent bucket scans.

### 4. `POST /api/s3/scan`
Triggers a full scan of all accessible S3 buckets, persists snapshots, runs all 6 rules, upserts findings, syncs the unified `security_findings` table, and records an `s3_scan_history` entry.

### 5. `POST /api/s3/scan/{bucketName}`
Triggers a targeted single-bucket re-scan.

### 6. `GET /api/s3/findings`
Query parameters: `bucketName`, `severity`, `status`, `checkCategory`, `search`, `page`, `size`.

### 7. `GET /api/s3/findings/{findingId}`
Returns complete finding detail including `description`, `severityRuleBasis`, `evidence`, `riskExplanation`, `recommendation`, `remediationSteps`, `verificationGuidance`, `lastVerifiedAt`, and `lastVerificationNote`.

### 8. `POST /api/s3/findings/{findingId}/verify`
Re-fetches live S3 configuration for the finding's bucket and re-evaluates the matching security rule.
- Resolves (`status = RESOLVED`) **only** when the rule explicitly passes.
- Remains `OPEN` if the issue persists or if the S3 API check returns inconclusive (`ACCESS_DENIED`, `UNSUPPORTED`, `ERROR`).

### 9. `GET /api/s3/scans`
Paginated scan history (optional `bucketName` filter).

### 10. `POST /api/s3/demo/simulate-fix/{findingId}` (Demo Mode ONLY)
Simulates applying a manual fix inside `DemoSimulatedBucketProvider` when `ADOUD_S3_MODE=demo`. Returns HTTP `403 NOT_ALLOWED_IN_LIVE_MODE` in `localstack` and `aws` modes.

---

## Centralized Dashboard Endpoints

### 1. `GET /api/dashboard/overview`
Returns cross-service overview counts. Unimplemented modules (`totalEc2Instances`, `totalIamIdentities`) return `null` so the UI displays **Not Connected**.

### 2. `GET /api/dashboard/security-summary`
Returns totals and per-severity open/total distribution for charting.

### 3. `GET /api/dashboard/service-status`
Returns status cards for all 5 services (`s3`, `ec2`, `iam`, `cloudtrail`, `cloudwatch`).

### 4. `GET /api/dashboard/recent-alerts`
Returns the 15 most recent unified security findings.

### 5. `GET /api/dashboard/scan-history`
Paginated scan history across active modules.

---

## Settings & Audit Endpoints

### 1. `GET /api/settings/connection`
Returns active S3 mode, region, endpoint override, credential source description (never raw keys!), connection status, and active Spring profile.

### 2. `POST /api/settings/connection/test`
Executes a live `listBuckets()` connectivity check and updates `cloud_connections`.

### 3. `GET /api/settings/audit-logs`
Returns the 50 most recent audit log records.
