# PowerShell script to create ADOUD test S3 buckets in LocalStack
# Requires AWS CLI (aws) installed and LocalStack running at http://localhost:4566

param(
    [string]$Endpoint = "http://localhost:4566",
    [string]$Region = "us-east-1"
)

$ErrorActionPreference = "Stop"
$env:AWS_ACCESS_KEY_ID = "test"
$env:AWS_SECRET_ACCESS_KEY = "test"
$env:AWS_DEFAULT_REGION = $Region

Write-Host "Creating ADOUD test buckets in LocalStack ($Endpoint)..." -ForegroundColor Cyan

function Invoke-S3 {
    param([string[]]$CmdArgs)
    aws --endpoint-url $Endpoint s3api @CmdArgs
}

# 1. Access logs bucket
Invoke-S3 @("create-bucket", "--bucket", "adoud-access-logs", "--region", $Region) | Out-Null
Invoke-S3 @("put-public-access-block", "--bucket", "adoud-access-logs", "--public-access-block-configuration", "BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true")
Invoke-S3 @("put-bucket-encryption", "--bucket", "adoud-access-logs", "--server-side-encryption-configuration", '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}')
Invoke-S3 @("put-bucket-versioning", "--bucket", "adoud-access-logs", "--versioning-configuration", "Status=Enabled")

# 2. Secure bucket
Invoke-S3 @("create-bucket", "--bucket", "adoud-prod-secure-data", "--region", $Region) | Out-Null
Invoke-S3 @("put-public-access-block", "--bucket", "adoud-prod-secure-data", "--public-access-block-configuration", "BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true")
Invoke-S3 @("put-bucket-encryption", "--bucket", "adoud-prod-secure-data", "--server-side-encryption-configuration", '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"},"BucketKeyEnabled":true}]}')
Invoke-S3 @("put-bucket-versioning", "--bucket", "adoud-prod-secure-data", "--versioning-configuration", "Status=Enabled")
Invoke-S3 @("put-bucket-logging", "--bucket", "adoud-prod-secure-data", "--bucket-logging-status", '{"LoggingEnabled":{"TargetBucket":"adoud-access-logs","TargetPrefix":"prod-secure-data/"}}')

# 3. Potentially public bucket
Invoke-S3 @("create-bucket", "--bucket", "adoud-public-assets-risk", "--region", $Region) | Out-Null
Invoke-S3 @("put-public-access-block", "--bucket", "adoud-public-assets-risk", "--public-access-block-configuration", "BlockPublicAcls=false,IgnorePublicAcls=false,BlockPublicPolicy=false,RestrictPublicBuckets=false")
Invoke-S3 @("put-bucket-policy", "--bucket", "adoud-public-assets-risk", "--policy", '{"Version":"2012-10-17","Statement":[{"Sid":"PublicReadGetObject","Effect":"Allow","Principal":"*","Action":"s3:GetObject","Resource":"arn:aws:s3:::adoud-public-assets-risk/*"}]}')

# 4. Legacy ACL public-read bucket
Invoke-S3 @("create-bucket", "--bucket", "adoud-legacy-uploads", "--region", $Region) | Out-Null
Invoke-S3 @("put-bucket-acl", "--bucket", "adoud-legacy-uploads", "--acl", "public-read")
Invoke-S3 @("put-bucket-encryption", "--bucket", "adoud-legacy-uploads", "--server-side-encryption-configuration", '{"Rules":[{"ApplyServerSideEncryptionByDefault":{"SSEAlgorithm":"AES256"}}]}')

Write-Host "Done! Listing buckets:" -ForegroundColor Green
Invoke-S3 @("list-buckets")
