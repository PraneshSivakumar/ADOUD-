# ADOUD — Render Deployment Guide

ADOUD uses [render.yaml](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/render.yaml) to deploy two Render services from your GitHub repository:

## 1. Backend Web Service (`adoud-backend`)
- **Runtime:** Docker ([backend/Dockerfile](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/Dockerfile))
- **Root Directory:** `backend`
- **Health Check Path:** `/actuator/health`
- **Dynamic Port:** Binds to `${PORT}` automatically via `ENTRYPOINT` and `server.port: ${PORT:${SERVER_PORT:8080}}`.
- **Required Render Environment Variables:**
  - `SPRING_PROFILES_ACTIVE=production`
  - `ADOUD_S3_MODE=aws`
  - `AWS_REGION=ap-south-1` (or your AWS region)
  - `ADOUD_CORS_ALLOWED_ORIGINS=https://<your-frontend>.onrender.com`
  - `SUPABASE_DB_HOST`, `SUPABASE_DB_PORT=5432`, `SUPABASE_DB_NAME=postgres`, `SUPABASE_DB_USERNAME=postgres`, `SUPABASE_DB_PASSWORD`, `SUPABASE_DB_SSLMODE=require`
  - `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (read-only IAM user)

## 2. Frontend Static Site (`adoud-frontend`)
- **Root Directory:** `frontend`
- **Build Command:** `npm install && npm run build`
- **Publish Directory:** `dist`
- **SPA Rewrite Rule:** `/* -> /index.html` (prevents 404 on nested routes like `/s3`, `/findings/1`, `/cloudwatch`)
- **Required Render Environment Variable:**
  - `VITE_API_BASE_URL=https://<your-backend>.onrender.com/api`

## 3. Deploy via Render Blueprint
1. Push your repository to GitHub.
2. In Render Dashboard, click **New + -> Blueprint** and select your `adoud` repo.
3. Fill in the `sync: false` secrets (`SUPABASE_DB_*`, `AWS_*`, `ADOUD_CORS_ALLOWED_ORIGINS`, `VITE_API_BASE_URL`).
4. Deploy and verify `https://<your-backend>.onrender.com/actuator/health` returns `{"status":"UP"}`.
