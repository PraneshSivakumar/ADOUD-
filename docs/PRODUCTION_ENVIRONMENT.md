# ADOUD — Production Environment Reference

## Local vs Production Profiles
- **Local (`SPRING_PROFILES_ACTIVE=local`)**: Uses H2 file DB (`./data/adoud-local`) and `ADOUD_S3_MODE=localstack` (`http://localhost:4566`).
- **Production (`SPRING_PROFILES_ACTIVE=production`)**: Configured in [application-production.yml](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/application-production.yml):
  - Connects to Supabase PostgreSQL over SSL (`sslmode=require`)
  - Disables H2 console (`spring.h2.console.enabled=false`)
  - Sets `ADOUD_S3_MODE=aws` (real AWS endpoints, `path-style-access: false`)
  - Restricts CORS to `ADOUD_CORS_ALLOWED_ORIGINS` (no wildcard `*`)
