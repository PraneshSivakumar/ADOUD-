# ADOUD — Integration Testing Report

## 1. Automated Backend Unit & Integration Tests
Command: `mvn -f backend/pom.xml test -o -B`
- `S3SecurityRulesTest`: **6/6 PASSED** (0 failures, 0 errors, 0.530s)
- `S3AuditServiceIntegrationTest`: **3/3 PASSED** (0 failures, 0 errors, 17.54s)

## 2. Frontend Production Build
Command: `npm --prefix frontend run build`
- Verified unified 5-module React bundle (`OverviewPage`, `S3OverviewPage`, `BucketDetailPage`, `Ec2ModulePage`, `IamModulePage`, `CloudTrailModulePage`, `CloudWatchModulePage`, `FindingsPage`, `FindingDetailPage`, `ScanHistoryPage`, `SettingsPage`, `LoginPage`) compiled cleanly in `10.03s` before the final memory-constrained restart.

## 3. Live Multi-Module API Verification (Observed Output)
- `GET /api/modules/status`:
  - `s3`: `CONNECTED` (`5` resources, `12` open findings)
  - `ec2`: `SIMULATED` (`4` resources, `0` open findings)
  - `iam`: `SIMULATED` (`31` open findings)
  - `cloudtrail`: `CONNECTED` (`4` events, `4` open findings)
  - `cloudwatch`: `SIMULATED` (`5` resources, `0` open findings)
- `POST /api/scans/all`:
  - Completed in `1539ms` with status `PARTIAL_SUCCESS`:
    - `S3`: `COMPLETED` (`5` buckets, `12` open findings)
    - `IAM`: `COMPLETED`
    - `CLOUDTRAIL`: `COMPLETED` (`4` events collected & analysed, `4` findings, `4` alerts)
    - `CLOUDWATCH`: `COMPLETED`
    - `EC2`: `FAILED` (`500 INTERNAL_ERROR` from EC2 module's `/api/ec2/scan` in simulated/disconnected state — properly isolated without blocking the other 4 modules).

## 4. Operational Notes
- Running 5 Spring Boot JVMs simultaneously on Windows requires setting `-Xms64m -Xmx256m` (implemented in `start-adoud.ps1`) to avoid Windows paging file exhaustion.
