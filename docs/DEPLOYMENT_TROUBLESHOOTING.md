# ADOUD — Deployment Troubleshooting

1. **404 on Page Refresh in Render Static Site**:
   - Ensure the Render rewrite rule `/* -> /index.html` is configured (included in `render.yaml`).
2. **CORS Error Between Frontend & Backend**:
   - Verify `ADOUD_CORS_ALLOWED_ORIGINS` on `adoud-backend` matches your exact `https://<frontend>.onrender.com` URL (no trailing slash).
3. **Database Connection Refused / SSL Error**:
   - Verify `SUPABASE_DB_HOST`, `SUPABASE_DB_PASSWORD`, and `SUPABASE_DB_SSLMODE=require` are set in Render's backend Environment tab.
4. **Render Health Check Fails**:
   - Confirm `healthCheckPath: /actuator/health` is set and `backend/Dockerfile` binds to `-Dserver.port=${PORT:-8080}`.
5. **AWS `AccessDenied` or `STS` Error**:
   - Ensure the IAM user configured in Render has the read-only policy from [AWS_PERMISSIONS.md](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/docs/AWS_PERMISSIONS.md).
