# =====================================================================
# ADOUD — Unified 5-Module Startup Script (Windows PowerShell)
# Starts Virtual S3/CloudTrail Cloud (4566), all 5 Spring Boot backends
# (8080-8084 with -Xmx256m memory caps), and the unified React UI (5173).
# =====================================================================

$ErrorActionPreference = "Continue"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$Downloads = Join-Path $env:USERPROFILE "Downloads"

Write-Host "Starting ADOUD Centralized Cloud Security Platform..." -ForegroundColor Cyan

# 1. Virtual S3 & CloudTrail Cloud (port 4566)
Start-Process -FilePath "node" -ArgumentList "`"$Root\virtual-cloud\server.js`"" -WindowStyle Minimized

# 2. Central + S3 Backend (port 8080)
Start-Process -FilePath "java" -ArgumentList "-Xms64m -Xmx256m -jar `"$Root\backend\target\adoud-backend-1.0.0.jar`" --spring.profiles.active=local --adoud.s3.mode=localstack" -WorkingDirectory $Root -WindowStyle Minimized

# 3. IAM Backend (port 8081)
$iamJar = "$Downloads\ADOUD-IAM-Permission-Auditor\backend\target\adoud-backend-1.0.0-SNAPSHOT.jar"
if (Test-Path $iamJar) {
    Start-Process -FilePath "java" -ArgumentList "-Xms64m -Xmx256m -jar `"$iamJar`" --server.port=8081" -WindowStyle Minimized
}

# 4. EC2 Backend (port 8082)
$ec2Jar = "$Downloads\EC2-Resource-Intelligence\EC2-Resource-Intelligence\backend\target\ec2-resource-intelligence-1.0.0.jar"
if (Test-Path $ec2Jar) {
    Start-Process -FilePath "java" -ArgumentList "-Xms64m -Xmx256m -jar `"$ec2Jar`" --server.port=8082" -WindowStyle Minimized
}

# 5. CloudTrail Backend (port 8083)
$ctJar = "$Downloads\CloudTrail\CloudTrail\backend\target\cloudtrail-detector-0.1.0-SNAPSHOT.jar"
if (Test-Path $ctJar) {
    $env:AWS_ACCESS_KEY_ID = "test"
    $env:AWS_SECRET_ACCESS_KEY = "test"
    Start-Process -FilePath "java" -ArgumentList "-Xms64m -Xmx256m -jar `"$ctJar`" --server.port=8083 --adoud.cloudtrail.mode=LOCALSTACK --adoud.cloudtrail.localstack.endpoint=http://localhost:4566 --adoud.cloudtrail.localstack.lookup-events-verified=true" -WindowStyle Minimized
}

# 6. CloudWatch Backend (port 8084)
$cwJar = "$Downloads\Amazon-CloudWatch\Amazon cloudwatch\backend\target\cloudwatch-module-0.1.0-SNAPSHOT.jar"
if (Test-Path $cwJar) {
    Start-Process -FilePath "java" -ArgumentList "-Xms64m -Xmx256m -jar `"$cwJar`" --server.port=8084 `"--spring.datasource.url=jdbc:h2:mem:adoud_cw;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS CLOUDWATCH`" --spring.datasource.driver-class-name=org.h2.Driver --spring.datasource.username=sa --spring.datasource.password= --spring.flyway.enabled=false --spring.jpa.hibernate.ddl-auto=create-drop" -WindowStyle Minimized
}

# 7. Unified React Frontend (port 5173)
Start-Process -FilePath "npm" -ArgumentList "--prefix `"$Root\frontend`" run dev -- --port 5173" -WindowStyle Minimized

Write-Host "All services launched! Open http://localhost:5173 in your browser after ~15 seconds." -ForegroundColor Green
