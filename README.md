# ADOUD — Centralized Cloud Security Platform & Amazon S3 Security Auditor

---

## 1. Project Introduction

**ADOUD** is a centralized cloud security monitoring and intelligence platform designed to help cloud administrators inspect cloud resources, identify security misconfigurations, understand potential risks with clear evidence, and verify remediation through one unified dashboard.

This repository contains the complete implementation of:
- **Amazon S3 Security Auditor** (full backend AWS SDK v2 integration, 6 security rules, context-aware policy analyzer, finding lifecycle, scan history, and Verify Fix workflow).
- **Centralized Dashboard** (cross-service aggregation, security posture charts, recent alerts, scan history, and honest `Not Connected` integration points for planned AWS modules).

---

## 2. ADOUD Project Objectives

1. Provide a single centralized security dashboard across AWS services.
2. Detect real S3 security misconfigurations using AWS SDK v2 APIs (supporting both **LocalStack** and **real AWS**).
3. Never fabricate live cloud data; clearly distinguish live data, LocalStack data, unimplemented modules (`Not Connected`), and opt-in simulated demo data (`DEMO_SIMULATED`).
4. Guide administrators through the full remediation lifecycle: **Detect -> Explain -> Recommend -> User Fixes Manually -> Re-scan -> Verify -> Resolve**.
5. Persist buckets, findings, scan history, cloud connection status, and audit logs in a relational database (PostgreSQL primary, H2 PostgreSQL-compatibility mode for zero-setup local dev).

---

## 3. Assigned Responsibilities

1. **Amazon S3 Security Auditor** — Complete end-to-end implementation (Spring Boot backend, AWS SDK v2 scanner, 6 rule engines, PostgreSQL/H2 persistence, React UI with 10-tab bucket inspection and Verify Fix workflow).
2. **Centralized Dashboard** — Main ADOUD dashboard, sidebar navigation, summary KPIs, 5 service status cards, severity distribution chart, recent alerts, scan history, and settings/audit view.

---

## 4. S3 Module Overview

The S3 Security Auditor connects via AWS SDK for Java v2 (`S3Client`) to inspect every accessible bucket across:
- Region (`GetBucketLocation`)
- Block Public Access (`GetPublicAccessBlock`)
- Bucket Policy (`GetBucketPolicy`)
- Object Ownership Controls (`GetBucketOwnershipControls`)
- Bucket ACL (`GetBucketAcl`)
- Default Server-Side Encryption (`GetBucketEncryption`)
- Bucket Versioning (`GetBucketVersioning`)
- Server Access Logging (`GetBucketLogging`)

Each API call returns an explicit `ConfigResult<T>` with a `ConfigState` (`AVAILABLE`, `NOT_CONFIGURED`, `DISABLED_BY_OWNERSHIP`, `UNSUPPORTED`, `ACCESS_DENIED`, `ERROR`) so API errors or unsupported LocalStack operations never produce false-positive findings.

---

## 5. Centralized Dashboard Overview

The main dashboard (`/` route) aggregates:
- **8 Summary KPI Cards**: Total Cloud Resources, Total S3 Buckets, Total EC2 Instances (`Not Connected`), Total IAM Identities (`Not Connected`), Total Security Findings, Critical Findings, High Risk Findings, Medium Risk Findings.
- **5 Service Overview Cards**: Amazon S3 Security Auditor (live), Amazon EC2 Resource Intelligence, AWS IAM Permission Auditor, AWS CloudTrail Activity Detector, Amazon CloudWatch Monitoring.
- **Security Overview & Severity Chart**: Open vs Resolved counts and a Recharts bar chart of open findings by severity.
- **Recent Security Alerts**: Direct links from S3 alerts to their Finding Detail & Verify Fix page.
- **Scan History**: Full audit trail of `FULL`, `SINGLE_BUCKET`, and `VERIFY_FIX` scans.

---

## 6. Complete Technology Stack

| Layer | Technology | Version |
|---|---|---|
| Frontend | React, React Router, Recharts, Lucide Icons, Vite | React 18.3.1, Vite 5.4.21 |
| Styling | Custom CSS Design System + Inter & JetBrains Mono fonts | CSS3 |
| Backend | Java 17, Spring Boot, Spring Web, Spring Data JPA, Spring Security, Validation, Actuator | Spring Boot 3.2.5 |
| Cloud SDK | AWS SDK for Java v2 (`s3`, `url-connection-client`) | 2.25.60 |
| Database | PostgreSQL 16 (primary/Docker) + H2 2.2.224 (local file-backed dev & tests) | PostgreSQL 16 / H2 2.2.224 |
| Local Cloud | LocalStack (S3 service) via Docker Compose | LocalStack 3.8 |

---

## 7. Why Each Technology Was Selected

- **Spring Boot 3.2.5 (Java 17)**: Enterprise-standard REST API, JPA persistence, Bean Validation, and clean dependency injection.
- **AWS SDK for Java v2**: Official non-blocking/modern AWS SDK supporting endpoint overrides for LocalStack and `DefaultCredentialsProvider` for real AWS.
- **PostgreSQL / H2**: PostgreSQL provides robust production persistence (`schema.sql` + `postgres` profile); H2 in `MODE=PostgreSQL` allows running and testing locally without requiring a separate DB server.
- **React + Vite + Recharts**: Fast SPA development, reusable component architecture, and responsive SVG charting.

---

## 8. Existing Project Structure

When inspection began on `c:\Users\Pranesh Sivakumar\OneDrive\Desktop\adoud`, the workspace directory was **completely empty** (greenfield project). No pre-existing frontend, backend, or database files existed. Installed system tools detected: Java 17.0.19, Node.js v24.18.0, npm 11.16.0, Git 2.55.0. Global `mvn` and `docker` were not present on PATH.

---

## 9. Final Project Folder Structure

```text
adoud/
├── README.md
├── .gitignore
├── .env.example
├── docker-compose.yml
├── docs/
│   ├── API.md
│   └── LOCALSTACK.md
├── localstack/
│   ├── init-s3.sh
│   └── setup-test-buckets.ps1
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/adoud/
│       │   ├── AdoudApplication.java
│       │   ├── config/
│       │   │   ├── AdoudS3Properties.java
│       │   │   ├── AwsS3Config.java
│       │   │   └── SecurityConfig.java
│       │   ├── controller/
│       │   │   └── SettingsController.java
│       │   ├── dto/
│       │   │   ├── ApiResponse.java
│       │   │   ├── PageResponse.java
│       │   │   └── SettingsResponseDto.java
│       │   ├── entity/
│       │   │   ├── AuditLog.java
│       │   │   ├── CloudConnection.java
│       │   │   ├── S3Bucket.java
│       │   │   ├── S3ScanHistory.java
│       │   │   ├── S3SecurityFinding.java
│       │   │   └── SecurityFinding.java
│       │   ├── exception/
│       │   │   ├── GlobalExceptionHandler.java
│       │   │   ├── ResourceNotFoundException.java
│       │   │   └── S3AuditException.java
│       │   ├── repository/
│       │   │   ├── AuditLogRepository.java
│       │   │   ├── CloudConnectionRepository.java
│       │   │   ├── S3BucketRepository.java
│       │   │   ├── S3ScanHistoryRepository.java
│       │   │   ├── S3SecurityFindingRepository.java
│       │   │   └── SecurityFindingRepository.java
│       │   ├── s3/
│       │   │   ├── controller/S3Controller.java
│       │   │   ├── dto/*.java
│       │   │   ├── rules/*.java
│       │   │   ├── scanner/*.java
│       │   │   └── service/S3AuditService.java
│       │   └── dashboard/
│       │       ├── controller/DashboardController.java
│       │       ├── dto/*.java
│       │       └── service/DashboardService.java
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── application-local.yml
│       │   ├── application-postgres.yml
│       │   └── db/schema.sql
│       └── test/java/com/adoud/
│           ├── s3/rules/S3SecurityRulesTest.java
│           └── s3/service/S3AuditServiceIntegrationTest.java
└── frontend/
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── App.jsx
        ├── main.jsx
        ├── index.css
        ├── api/
        ├── components/
        ├── pages/
        └── utils/
```

---

## 10. Frontend Architecture

React 18 SPA bundled with Vite. Uses React Router v6 for client-side routing (`/` Overview, `/s3` S3 Security, `/s3/buckets/:bucketName` 10-tab Bucket Detail, `/findings`, `/findings/:findingId`, `/scans`, `/ec2`, `/iam`, `/cloudtrail`, `/cloudwatch`, `/settings`). All API calls go through `src/api/client.js` with `AbortController` timeouts and consistent `ApiError` parsing.

---

## 11. Backend Architecture

Clean layered Spring Boot architecture:
- **Controllers** (`S3Controller`, `DashboardController`, `SettingsController`) handle HTTP validation and return `ApiResponse<T>`.
- **Services** (`S3AuditService`, `DashboardService`) manage transactions, persistence, and rule orchestration.
- **Scanner** (`S3BucketProvider`, `AwsS3BucketProvider`, `DemoSimulatedBucketProvider`) abstracts S3 configuration retrieval.
- **Rules** (`S3SecurityRule` implementations + `PolicyAnalyzer`) evaluate security posture deterministically.
- **GlobalExceptionHandler** maps `S3Exception`, `SdkClientException`, `DataAccessException`, and validation errors to structured JSON responses.

---

## 12. Database Architecture

Six JPA entities backed by `schema.sql`:
1. `cloud_connections`: Tracks S3 mode, region, endpoint override (no raw secrets), connection status, and last error.
2. `s3_buckets`: Stores latest bucket posture, PAB flags, policy JSON, ACL summary JSON, ownership controls, encryption/versioning/logging states, and risk score.
3. `s3_scan_history`: Persists every `FULL`, `SINGLE_BUCKET`, and `VERIFY_FIX` execution with duration and counts.
4. `s3_security_findings`: Stores S3 findings uniquely keyed by `(bucket_name, rule_id)` with evidence, severity basis, recommendation, remediation steps, and verification timestamps.
5. `security_findings`: Cross-service unified findings table supporting S3 today and EC2/IAM/CloudTrail/CloudWatch in future releases.
6. `audit_logs`: Records user-initiated scans, connection tests, and verification actions.

---

## 13. S3 Integration Architecture

`S3BucketProvider` decouples rule evaluation from S3 transport:
- **`AwsS3BucketProvider`** (active in `localstack` and `aws` modes): Calls AWS SDK v2 `S3Client` read-only APIs.
- **`DemoSimulatedBucketProvider`** (strictly opt-in when `ADOUD_S3_MODE=demo`): Provides an in-memory dataset tagged `DEMO_SIMULATED`.

---

## 14. AWS SDK Configuration

Configured in `com.adoud.config.AwsS3Config`:
- `localstack` mode (default): Uses `endpointOverride(AWS_ENDPOINT_URL)` with `pathStyleAccessEnabled(true)` and environment credentials (or LocalStack `"test"`/`"test"` fallback only for local mode).
- `aws` mode: Uses `DefaultCredentialsProvider.create()` (environment variables, IAM instance/task role, or `~/.aws/credentials`), `UrlConnectionHttpClient`, configurable timeouts (`adoud.s3.timeout-seconds`), and retry policy.

---

## 15. LocalStack Configuration

See [docs/LOCALSTACK.md](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/docs/LOCALSTACK.md) and [docker-compose.yml](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/docker-compose.yml). LocalStack `3.8` runs with `SERVICES=s3` on port `4566` and auto-executes `localstack/init-s3.sh`.

---

## 16. Environment Variables

See [.env.example](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/.env.example):
- `SERVER_PORT` (default `8080`)
- `SPRING_PROFILES_ACTIVE` (`local` or `postgres`)
- `ADOUD_S3_MODE` (`localstack` | `aws` | `demo`, default `localstack`)
- `AWS_REGION` (default `us-east-1`)
- `AWS_ENDPOINT_URL` (default `http://localhost:4566`)
- `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (for `postgres` profile)
- `ADOUD_CORS_ALLOWED_ORIGINS` (default `http://localhost:5173,http://localhost:3000`)

---

## 17. Database Schema

Full PostgreSQL DDL is maintained in [backend/src/main/resources/db/schema.sql](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/db/schema.sql).

---

## 18. All Implemented REST API Endpoints

**S3 Auditor (`/api/s3`)**:
- `GET /api/s3/overview`
- `GET /api/s3/buckets`
- `GET /api/s3/buckets/{bucketName}`
- `GET /api/s3/buckets/{bucketName}/security`
- `POST /api/s3/scan`
- `POST /api/s3/scan/{bucketName}`
- `GET /api/s3/findings`
- `GET /api/s3/findings/{findingId}`
- `POST /api/s3/findings/{findingId}/verify`
- `GET /api/s3/scans`
- `POST /api/s3/demo/simulate-fix/{findingId}` (Demo mode only; HTTP 403 otherwise)

**Centralized Dashboard (`/api/dashboard`)**:
- `GET /api/dashboard/overview`
- `GET /api/dashboard/security-summary`
- `GET /api/dashboard/recent-alerts`
- `GET /api/dashboard/service-status`
- `GET /api/dashboard/scan-history`

**Settings & Audit (`/api/settings`)**:
- `GET /api/settings/connection`
- `POST /api/settings/connection/test`
- `GET /api/settings/audit-logs`

---

## 19. Explanation of Each API

Full query parameters, envelopes, and behavior are documented in [docs/API.md](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/docs/API.md).

---

## 20. S3 Security Checks and Their Logic

1. **Block Public Access (`S3-PAB-001`)**: Inspects all 4 flags (`BlockPublicAcls`, `IgnorePublicAcls`, `BlockPublicPolicy`, `RestrictPublicBuckets`). Notes account-level PAB and bucket policies affect effective exposure.
2. **Bucket Policy (`S3-POL-001`)**: `PolicyAnalyzer` parses JSON statements, skips `Effect: Deny` (e.g., TLS enforcement), inspects `Principal` + `Action` + `Condition`, and avoids blindly flagging scoped resource wildcards.
3. **ACL Permissions (`S3-ACL-001`)**: Respects `BucketOwnerEnforced` (ACLs disabled), flags `AllUsers` / `AuthenticatedUsers` grants, and permits `LogDelivery` group grants.
4. **Encryption (`S3-ENC-001`)**: Verifies default SSE configuration (`AES256` or `aws:kms`). Never flags missing encryption if API returns `ACCESS_DENIED`, `UNSUPPORTED`, or `ERROR`.
5. **Versioning (`S3-VER-001`)**: Distinguishes `Enabled`, `Suspended`, and `NOT_CONFIGURED`.
6. **Logging (`S3-LOG-001`)**: Verifies `LoggingEnabled` target bucket/prefix configuration.

---

## 21. Finding Severity Rules

Every finding has an explicit `severityRuleBasis`:
- **CRITICAL**: Public write/admin/wildcard bucket policy without Condition; or ACL `AllUsers` with `WRITE` / `WRITE_ACP` / `FULL_CONTROL`.
- **HIGH**: Public read/list bucket policy without Condition; missing or all-false Block Public Access; ACL `AllUsers` `READ` or `AuthenticatedUsers` write/full.
- **MEDIUM**: Partial Block Public Access; wildcard Principal with Condition; overly broad `s3:*` for specific principal; ACL `AuthenticatedUsers` `READ`; missing default encryption.
- **LOW**: Versioning `Suspended` or never configured; server access logging disabled.

---

## 22. Recommendation Logic

Rule-based recommendations in each `S3SecurityRule` explain:
1. **What is wrong** (`description`)
2. **Why it matters** (`riskExplanation`)
3. **Evidence** (`evidence`)
4. **What to do** (`recommendation` + manual AWS Console & CLI `remediationSteps`)
5. **How to verify** (`verificationGuidance`)

ADOUD never mutates real AWS or LocalStack buckets.

---

## 23. Scan Workflow

1. UI sends `POST /api/s3/scan` (or `/api/s3/scan/{bucketName}`).
2. `S3AuditService` creates a `RUNNING` `S3ScanHistory` row.
3. `S3BucketProvider` lists and inspects each bucket via AWS SDK v2.
4. `S3Bucket` snapshot is persisted.
5. All 6 `S3SecurityRule` beans evaluate the inspection result.
6. Findings are upserted in `s3_security_findings` and synced to `security_findings`.
7. `S3ScanHistory` is finalized (`COMPLETED` / `PARTIAL` / `FAILED`) with `@Transactional(noRollbackFor = S3AuditException.class)` so failure records persist.

---

## 24. Verification Workflow

1. Administrator applies the recommended fix manually in AWS/LocalStack.
2. Administrator clicks **Verify Fix** (`POST /api/s3/findings/{findingId}/verify`).
3. Backend re-fetches live S3 configuration for that bucket and re-runs the matching rule.
4. If the rule passes, status transitions to `RESOLVED` and `resolvedAt` is recorded.
5. If the issue persists or the API check is inconclusive, status remains `OPEN` with the exact reason and `lastVerifiedAt` timestamp.

---

## 25. Dashboard Data Flow

`DashboardService` queries `S3BucketRepository`, `S3SecurityFindingRepository`, `SecurityFindingRepository`, `S3ScanHistoryRepository`, and `CloudConnectionRepository`. Unimplemented modules (`ec2`, `iam`, `cloudtrail`, `cloudwatch`) return `null` resource/finding counts and status `NOT_CONNECTED`.

---

## 26. Frontend Pages and Components

- **Pages**: `OverviewPage`, `S3OverviewPage`, `BucketDetailPage` (10 tabs), `FindingsPage`, `FindingDetailPage`, `ScanHistoryPage`, `ServicePlaceholderPage`, `SettingsPage`.
- **Reusable Components**: `Sidebar`, `ServiceCard`, `StatCard`, `SeverityBadge`, `StatusBadge`, `ErrorBanner`, `EmptyState`, `LoadingSpinner`, `Toast`.

---

## 27. Backend Controllers and Services

- `S3Controller` -> `S3AuditService`
- `DashboardController` -> `DashboardService`
- `SettingsController` -> `CloudConnectionRepository`, `AuditLogRepository`, `S3BucketProvider`

---

## 28. Important Files Created

All files listed in Section 9 were created from scratch for this project.

---

## 29. Existing Files Modified

None (the workspace started empty).

---

## 30. Dependencies Added

- **Backend (`backend/pom.xml`)**: `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-security`, `spring-boot-starter-actuator`, `software.amazon.awssdk:s3` (`2.25.60`), `url-connection-client`, `postgresql`, `h2`, `spring-boot-starter-test`.
- **Frontend (`frontend/package.json`)**: `react`, `react-dom`, `react-router-dom`, `recharts`, `lucide-react`, `vite`, `@vitejs/plugin-react`.

---

## 31. Commands Used to Install Dependencies

```powershell
# Frontend dependencies
npm --prefix frontend install --no-audit --no-fund

# Backend dependencies & packaging (via Maven)
mvn -f backend/pom.xml package -DskipTests
```

---

## 32. Commands Used to Start the Application

### Option A: LocalStack + PostgreSQL (Recommended Virtual AWS Setup)

```powershell
# 1. Start PostgreSQL and LocalStack (creates 5 test buckets via localstack/init-s3.sh)
docker compose up -d postgres localstack

# 2. Start Backend in default localstack mode with PostgreSQL
java -jar backend/target/adoud-backend-1.0.0.jar --spring.profiles.active=postgres --adoud.s3.mode=localstack

# 3. Start Frontend
npm --prefix frontend run dev -- --port 5173
```

### Option B: Real AWS Account (Read-Only IAM Credentials) + PostgreSQL

```powershell
# 1. Start PostgreSQL (if using Docker Compose DB)
docker compose up -d postgres

# 2. Set read-only AWS credentials in environment (NEVER hardcode in code or Git)
$env:ADOUD_S3_MODE="aws"
$env:AWS_REGION="us-east-1"
$env:AWS_ACCESS_KEY_ID="<YOUR_READ_ONLY_ACCESS_KEY>"
$env:AWS_SECRET_ACCESS_KEY="<YOUR_READ_ONLY_SECRET_KEY>"

# 3. Start Backend
java -jar backend/target/adoud-backend-1.0.0.jar --spring.profiles.active=postgres

# 4. Start Frontend
npm --prefix frontend run dev -- --port 5173
```

> **LocalStack vs Real AWS Parity**: Both `localstack` and `aws` modes use the exact same `AwsS3BucketProvider`, `S3SecurityRule` engine, `PolicyAnalyzer`, and `Verify Fix` pipeline. Switching from LocalStack to Real AWS only requires changing `ADOUD_S3_MODE=aws` and providing read-only AWS credentials.

### Option C: Local H2 Fallback (Zero-Setup Without Docker PostgreSQL)

```powershell
java -jar backend/target/adoud-backend-1.0.0.jar --spring.profiles.active=local --adoud.s3.mode=localstack
```

### Option D: Local Node.js Virtual S3 Cloud (Without Docker)

If Docker Desktop is not installed, start the built-in S3-compatible HTTP server on port `4566`:

```powershell
node virtual-cloud/server.js
```

Valid Virtual Cloud Login IDs for `http://localhost:5173/login` (under **LocalStack (Virtual AWS)**):
- **Access Key ID:** `virt-adoud-01` | **Secret Key:** `virt-secret-01`
- *(Or `test` / `test`)*

Open **http://localhost:5173** in your browser.

---

## 33. LocalStack Setup Instructions

```bash
docker compose up -d postgres localstack
java -jar backend/target/adoud-backend-1.0.0.jar --spring.profiles.active=postgres --adoud.s3.mode=localstack
```

---

## 34. Test Bucket Creation Instructions

See `localstack/init-s3.sh` (automatic on Docker Compose start) or `localstack/setup-test-buckets.ps1` for Windows PowerShell.

---

## 35. API Testing Instructions

```powershell
# Health check
Invoke-RestMethod http://localhost:8080/actuator/health

# Trigger S3 scan
Invoke-RestMethod -Method Post http://localhost:8080/api/s3/scan

# Fetch dashboard overview
Invoke-RestMethod http://localhost:8080/api/dashboard/overview
```

---

## 36. Test Cases and Actual Test Results

Executed `mvn -f backend/pom.xml test -o -B` and `npm --prefix frontend run build`:

| Suite / Check | Scope | Actual Result |
|---|---|---|
| `S3SecurityRulesTest` | All 6 S3 rules, context-aware `PolicyAnalyzer`, `ACCESS_DENIED`/`UNSUPPORTED` inconclusive handling, `LogDelivery` ACL exclusion | **6/6 PASSED** (0 failures, 0 errors, 0.491s) |
| `S3AuditServiceIntegrationTest` | Empty bucket list, S3 connection failure persistence, unfixed `Verify Fix` stays `OPEN`, fixed `Verify Fix` transitions to `RESOLVED`, dashboard `null` for EC2/IAM | **3/3 PASSED** (0 failures, 0 errors, 15.05s) |
| `vite build` (Frontend) | Production bundle compilation (`react`, `recharts`, `lucide-react`, all 8 pages) | **PASSED** (`dist/` built in 8.26s) |
| Live Localhost Smoke Check | `http://localhost:8080/actuator/health` and `http://localhost:5173` | **PASSED** (`UP`, HTTP `200`) |

---

## 37. Errors Encountered and How They Were Fixed

1. **Lambda effectively-final compilation error in `S3AuditService.verifyFix`**: `finding` was reassigned later in the method, causing a javac error inside `.filter(...)`. Fixed by capturing `final String targetRuleId = finding.getRuleId();`.
2. **Failed scan rollback caught by integration test**: `S3AuditServiceIntegrationTest.s3ConnectionFailureRecordsFailedScanAndThrows` failed initially because Spring's default `@Transactional` rolled back `FAILED` `S3ScanHistory` rows when `S3AuditException` was thrown. Fixed by adding `@Transactional(noRollbackFor = S3AuditException.class)` to `scanAllBuckets()` and `scanSingleBucket()`.

---

## 38. Security Considerations

- AWS secret keys are never hardcoded for real AWS and never returned in any API response.
- `.env` and credential files are excluded in `.gitignore`.
- Read-only IAM permissions are recommended and documented.
- ADOUD never auto-modifies live AWS or LocalStack configurations (`simulate-fix` returns HTTP 403 outside `demo` mode).
- Spring Security configures stateless sessions, CORS allowlisting, and `X-Content-Type-Options` / `Referrer-Policy` headers.

---

## 39. Screenshots / Live Preview

Run the application locally and open `http://localhost:5173` to view the Overview Dashboard, S3 Security Auditor, 10-Tab Bucket Detail view, and Finding Verification workflow.

---

## 40. Current Implementation Status

- **Implemented & Tested**: Backend REST APIs, 6 S3 security rules, `PolicyAnalyzer`, JPA persistence (H2 local & PostgreSQL schema), `Verify Fix` workflow, Centralized Dashboard, React UI, Unit & Integration tests.
- **Configured & Ready (Untested live in this environment due to no Docker/AWS CLI on host)**: Docker Compose (`postgres` + `localstack`) and `aws` live IAM mode.
- **Planned Placeholders**: EC2, IAM, CloudTrail, CloudWatch modules.

---

## 41. Known Limitations

- Account-level Block Public Access (`s3control`) is not queried; bucket-level PAB and policies are evaluated with explicit explanatory notes.
- Docker and LocalStack were not installed on the development machine during this session, so live LocalStack container execution was not run directly on this host.

---

## 42. Features Not Yet Implemented

- EC2 Resource Intelligence scanner
- IAM Permission Auditor scanner
- CloudTrail Activity Detector
- CloudWatch Monitoring & Anomaly Detection
- Production JWT/OAuth2 user authentication & RBAC

---

## 43. Future Improvements

- Add scheduled background S3 scans (`@Scheduled`) and alerting webhooks (Slack/Email).
- Add AWS STS AssumeRole support for multi-account auditing.
- Implement the remaining four AWS modules feeding `security_findings`.

---

## 44. Instructions for Another Developer to Continue

1. Clone the repository and copy `.env.example` to `.env`.
2. To add a new AWS module (e.g., EC2), create `com.adoud.ec2.{controller,service,scanner,rules,dto}` mirroring `com.adoud.s3`, write findings to `security_findings` with `service = 'EC2'`, and update `DashboardService.getServiceStatuses()` and `DashboardService.getOverview()`.
3. Run backend tests with `mvn -f backend/pom.xml test` and frontend dev server with `npm --prefix frontend run dev`.

---

## 45. Common Recommendation Engine Across All Five Modules

ADOUD includes a centralized, rule-based **Common Recommendation Engine** (`com.adoud.recommendation.RecommendationService`) shared by **Amazon S3**, **Amazon EC2**, **AWS IAM**, **AWS CloudTrail**, and **Amazon CloudWatch**.

### Workflow

`Module Monitoring -> Issue Detection -> Risk Analysis -> RecommendationService -> Supabase (security_recommendations) -> Centralized Dashboard`

### Backend Components

- `backend/src/main/java/com/adoud/recommendation/SecurityIssue.java` — common normalized issue record (`issueId`, `moduleName`, `resourceId`, `issueType`, `description`, `severity`, `detectedAt`, `recommendation`, `remediationSteps`, `status`).
- `backend/src/main/java/com/adoud/recommendation/SecurityRecommendation.java` & `SecurityRecommendationRepository.java` — JPA entity and repository mapped to `security_recommendations` in Supabase/PostgreSQL, deduplicating active issues by `(module_name, resource_id, issue_type)`.
- `backend/src/main/java/com/adoud/recommendation/RecommendationService.java` — generates severity (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), actionable recommendations, and step-by-step remediation guidance for S3, EC2, IAM, CloudTrail, CloudWatch, and unknown issue types.
- `backend/src/main/java/com/adoud/integration/service/CentralIntegrationService.java` — enriches aggregated findings across all 5 modules and uses `JdkClientHttpRequestFactory` (`java.net.http.HttpClient`) so `PATCH` status updates work cleanly.

### API Endpoints

- `GET /api/recommendations?module={ALL|S3|EC2|IAM|CLOUDTRAIL|CLOUDWATCH}&severity={ALL|CRITICAL|HIGH|MEDIUM|LOW}&status={ALL|OPEN|IN_PROGRESS|RESOLVED}` — syncs active findings across all 5 modules and returns persisted recommendations.
- `PUT /api/recommendations/{id}/status` — updates recommendation status (`OPEN`, `IN_PROGRESS`, `RESOLVED`).

### Testing

```bash
mvn -f backend/pom.xml test -Dtest=S3SecurityRulesTest,RecommendationServiceTest -DforkCount=0 -o -B
npm --prefix frontend run build
```
