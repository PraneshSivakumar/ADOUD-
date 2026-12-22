#!/usr/bin/env bash
# Initializes sample S3 buckets in LocalStack with varied security postures
# for testing all 6 ADOUD S3 security checks.
# Note: Only run against isolated LocalStack — NEVER against real AWS.

set -euo pipefail

ENDPOINT="http://localhost:4566"
REGION="${DEFAULT_REGION:-us-east-1}"

echo "[ADOUD LocalStack Init] Creating test S3 buckets..."

# 1. Logging destination bucket (secure baseline)
awslocal s3api create-bucket --bucket adoud-access-logs --region "$REGION" || true
awslocal s3api put-public-access-block \
  --bucket adoud-access-logs \
  --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
awslocal s3api put-bucket-encryption \
  --bucket adoud-access-logs \
  --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}'
awslocal s3api put-bucket-versioning \
  --bucket adoud-access-logs \
  --versioning-configuration Status=Enabled
awslocal s3api put-bucket-acl \
  --bucket adoud-access-logs \
  --grant-write URI=http://acs.amazonaws.com/groups/s3/LogDelivery \
  --grant-read-acp URI=http://acs.amazonaws.com/groups/s3/LogDelivery || true

# 2. Fully secure production-style bucket
awslocal s3api create-bucket --bucket adoud-prod-secure-data --region "$REGION" || true
awslocal s3api put-public-access-block \
  --bucket adoud-prod-secure-data \
  --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
awslocal s3api put-bucket-encryption \
  --bucket adoud-prod-secure-data \
  --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"},"BucketKeyEnabled":true}]}'
awslocal s3api put-bucket-versioning \
  --bucket adoud-prod-secure-data \
  --versioning-configuration Status=Enabled
awslocal s3api put-bucket-logging \
  --bucket adoud-prod-secure-data \
  --bucket-logging-status '{"LoggingEnabled":{"TargetBucket":"adoud-access-logs","TargetPrefix":"prod-secure-data/"}}' || true

# 3. Potentially public bucket (missing PAB + public read policy)
awslocal s3api create-bucket --bucket adoud-public-assets-risk --region "$REGION" || true
awslocal s3api put-public-access-block \
  --bucket adoud-public-assets-risk \
  --public-access-block-configuration BlockPublicAcls=false,IgnorePublicAcls=false,BlockPublicPolicy=false,RestrictPublicBuckets=false
awslocal s3api put-bucket-policy \
  --bucket adoud-public-assets-risk \
  --policy '{"Version":"2012-10-17","Statement":[{"Sid":"PublicReadGetObject","Effect":"Allow","Principal":"*","Action":"s3:GetObject","Resource":"arn:aws:s3:::adoud-public-assets-risk/*"}]}'

# 4. Bucket with ACL public-read + no versioning + no logging (encryption enabled)
awslocal s3api create-bucket --bucket adoud-legacy-uploads --region "$REGION" || true
awslocal s3api put-bucket-acl --bucket adoud-legacy-uploads --acl public-read || true
awslocal s3api put-bucket-encryption \
  --bucket adoud-legacy-uploads \
  --server-side-encryption-configuration '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}'

# 5. Bucket with suspended versioning, no logging, private PAB, overly broad policy
awslocal s3api create-bucket --bucket adoud-analytics-staging --region "$REGION" || true
awslocal s3api put-public-access-block \
  --bucket adoud-analytics-staging \
  --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true
awslocal s3api put-bucket-versioning \
  --bucket adoud-analytics-staging \
  --versioning-configuration Status=Suspended
awslocal s3api put-bucket-policy \
  --bucket adoud-analytics-staging \
  --policy '{"Version":"2012-10-17","Statement":[{"Sid":"OverlyBroadAdmin","Effect":"Allow","Principal":{"AWS":"arn:aws:iam::000000000000:root"},"Action":"s3:*","Resource":["arn:aws:s3:::adoud-analytics-staging","arn:aws:s3:::adoud-analytics-staging/*"]}]}'

echo "[ADOUD LocalStack Init] Done. Buckets created:"
awslocal s3api list-buckets
