# ADOUD — Real AWS Account Setup Guide

## 1. Authentication Options
ADOUD uses AWS SDK for Java v2 (`DefaultCredentialsProvider` or explicit session credentials in backend memory):
1. **IAM Role** (when deployed on EC2/ECS/EKS)
2. **AWS IAM Identity Center / AWS CLI Profile** (`AWS_PROFILE=<profile>`)
3. **Read-Only IAM User / Temporary STS Credentials** (`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, optional `AWS_SESSION_TOKEN`)

Never hardcode AWS keys in source code, `application.yml`, or React `.env` files.

## 2. Verify Connection via STS `GetCallerIdentity`
When you connect AWS via `POST /api/environments/aws/connect` or switch to **AWS ACCOUNT** in the ADOUD dashboard:
1. Spring Boot initializes `StsClient` and calls `GetCallerIdentity`.
2. Retrieves your real 12-digit **AWS Account ID** and verifies credentials.
3. Saves the environment metadata in `environments` (never storing secret keys).
4. Switches `DynamicS3ClientManager` to `AWS_LIVE` mode.

See [AWS_PERMISSIONS.md](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/docs/AWS_PERMISSIONS.md) for the minimum read-only IAM policy.
