# ADOUD — Centralized Platform Architecture

## 1. System Topology

ADOUD integrates five independently developed Spring Boot 3 security modules behind one unified React + Vite frontend (`http://localhost:5173`) and one Central Integration & S3 Backend (`http://localhost:8080`):

| Layer | Component | Port | Responsibility |
|---|---|---|---|
| **Unified UI** | React 18 + Vite SPA (`adoud/frontend`) | `5173` | Single dark-sidebar dashboard, native pages for all 5 modules, Vite reverse proxy routing `/api/*` |
| **Central + S3 Backend** | `com.adoud.AdoudApplication` (`adoud/backend`) | `8080` | S3 Security Auditor, `CentralIntegrationService`, `CentralApiController`, `DashboardService`, `AuthController` |
| **IAM Module** | `ADOUD-IAM-Permission-Auditor` | `8081` | IAM Users, Groups, Roles, Policies, MFA & privilege escalation auditing |
| **EC2 Module** | `EC2-Resource-Intelligence` | `8082` | EC2 instances, Security Groups, utilization & finding verification |
| **CloudTrail Module** | `CloudTrail` (`cloudtrail-detector`) | `8083` | `LookupEvents` ingestion, 6 threat detection rules (`CT-RULE-001`..`006`), alerts |
| **CloudWatch Module** | `Amazon cloudwatch` | `8084` | Monitored resources, metric baselines, log groups, anomaly evaluation & alerts |
| **Local Cloud** | LocalStack (Docker) or `virtual-cloud/server.js` | `4566` | S3 REST XML/JSON + CloudTrail `LookupEvents` JSON 1.1 endpoint |

## 2. Central Integration Layer (`com.adoud.integration`)

- `CentralIntegrationService` performs concurrent (`CompletableFuture`) health checks (`GET /api/modules/status`), cross-module resource aggregation (`GET /api/resources`), unified finding normalization (`GET /api/findings`), centralized scan orchestration (`POST /api/scans/all` and `POST /api/scans/{module}`), and cross-module finding status updates (`PUT /api/findings/{id}/status`).
- Failure isolation: If any individual module fails during `Run All Security Scans`, `CentralIntegrationService` catches the error per module and returns `PARTIAL_SUCCESS` while allowing the other four modules to complete.
