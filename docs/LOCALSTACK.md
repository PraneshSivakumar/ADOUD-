# ADOUD — LocalStack & AWS S3 Setup Guide

This guide explains how to connect the ADOUD Amazon S3 Security Auditor to **LocalStack** for local testing or to a **real AWS account** using read-only IAM credentials.

---

## 1. LocalStack Quick Start (Docker Compose)

From the root `adoud/` directory:

```bash
docker compose up -d postgres localstack
```

Verify LocalStack health:

```bash
curl http://localhost:4566/_localstack/health
```

The compose file automatically mounts `localstack/init-s3.sh` into `/etc/localstack/init/ready.d/init-s3.sh`, which creates five sample S3 buckets covering secure and misconfigured postures:

| Bucket Name | Configured Posture | Expected Findings |
|---|---|---|
| `adoud-access-logs` | PAB on, AES256, Versioning Enabled, LogDelivery ACL | Clean (logging destination itself has no logging target) |
| `adoud-prod-secure-data` | PAB on, AES256 + Bucket Key, Versioning Enabled, Logging Enabled | **0 findings (SECURE)** |
| `adoud-public-assets-risk` | PAB all false, Public Read policy, No encryption, No versioning, No logging | Public Access (HIGH), Policy (HIGH), Encryption (MEDIUM), Versioning (LOW), Logging (LOW) |
| `adoud-legacy-uploads` | No PAB, ACL `public-read`, AES256, No versioning, No logging | Public Access (HIGH), ACL (HIGH), Versioning (LOW), Logging (LOW) |
| `adoud-analytics-staging` | PAB on, Versioning Suspended, Overly broad `s3:*` policy, No encryption, No logging | Policy (MEDIUM), Encryption (MEDIUM), Versioning (LOW), Logging (LOW) |

### Manual Windows PowerShell Bucket Setup

If you start LocalStack separately without the init hook, run:

```powershell
.\localstack\setup-test-buckets.ps1
```

---

## 2. Known LocalStack Limitations & API Differences

Do **not** assume LocalStack Community behaves identically to production AWS:

1. **Account-Level Block Public Access (`s3control:GetPublicAccessBlock`)**: Not scanned by default in ADOUD; requires account-level permissions and LocalStack Pro for full parity. ADOUD explicitly informs users that account-level Block Public Access and bucket policies affect effective exposure.
2. **Object Ownership Controls (`GetBucketOwnershipControls`)**: Older LocalStack Community versions may return `501 NotImplemented` or `400`. ADOUD maps this cleanly to `ConfigState.UNSUPPORTED` instead of crashing or flagging a false positive.
3. **Server Access Logging delivery**: LocalStack accepts `put-bucket-logging` / `get-bucket-logging`, though actual log file delivery timing and format differ from AWS.
4. **IAM / Bucket Policy enforcement**: LocalStack Community does not always enforce bucket policies identically to AWS IAM evaluation logic. ADOUD performs static JSON policy analysis (`PolicyAnalyzer`) independently of enforcement.
5. **Default Encryption in AWS vs LocalStack**: Since January 2023, real AWS automatically applies SSE-S3 encryption to new objects even without an explicit rule, though `GetBucketEncryption` may still be queried for explicit bucket configuration compliance. LocalStack versions vary in default encryption responses.

Whenever an S3 API returns `ACCESS_DENIED`, `UNSUPPORTED`, or `ERROR`, ADOUD **does not** generate a false finding claiming the control is disabled.

---

## 3. Running Against Real AWS (Read-Only)

Never hardcode AWS credentials in code or commit `.env` files to Git.

1. Create a **read-only IAM user or role** with only these S3 read permissions:
   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       {
         "Effect": "Allow",
         "Action": [
           "s3:ListAllMyBuckets",
           "s3:GetBucketLocation",
           "s3:GetBucketPublicAccessBlock",
           "s3:GetBucketPolicy",
           "s3:GetBucketAcl",
           "s3:GetBucketOwnershipControls",
           "s3:GetEncryptionConfiguration",
           "s3:GetBucketVersioning",
           "s3:GetBucketLogging"
         ],
         "Resource": "*"
       }
     ]
   }
   ```
2. Set environment variables before starting the backend:
   ```bash
   export ADOUD_S3_MODE=aws
   export AWS_REGION=us-east-1
   export AWS_ACCESS_KEY_ID=<your-read-only-key>
   export AWS_SECRET_ACCESS_KEY=<your-read-only-secret>
   ```
3. PowerShell equivalent:
   ```powershell
   $env:ADOUD_S3_MODE="aws"
   $env:AWS_REGION="us-east-1"
   $env:AWS_ACCESS_KEY_ID="<your-read-only-key>"
   $env:AWS_SECRET_ACCESS_KEY="<your-read-only-secret>"
   ```

ADOUD **never** modifies live AWS or LocalStack S3 configurations automatically.

---

## 4. Opt-In Simulated Demo Mode (`ADOUD_S3_MODE=demo`)

When Docker/LocalStack and AWS credentials are not available (for example, during a local UI walkthrough), you may explicitly opt into simulated mode:

```powershell
$env:ADOUD_S3_MODE="demo"
```

Safety guarantees:
- **Never enabled by default** (`application.yml` defaults to `localstack`).
- Every bucket, finding, and scan is tagged `dataSource: "DEMO_SIMULATED"`.
- A prominent orange banner is pinned at the top of the UI stating the data is simulated.
- `POST /api/s3/demo/simulate-fix/{findingId}` is rejected with HTTP `403 FORBIDDEN` in `localstack` and `aws` modes.
