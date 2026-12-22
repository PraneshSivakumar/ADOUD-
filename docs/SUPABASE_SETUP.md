# ADOUD — Supabase PostgreSQL Setup Guide

## 1. Create a Supabase Project
1. Sign in to [Supabase](https://supabase.com) and create a new project.
2. Open **Project Settings → Database** and note your connection parameters:
   - **Host**: `db.<your-project-ref>.supabase.co`
   - **Port**: `5432` (or `6543` for Transaction Pooler)
   - **Database**: `postgres`
   - **User**: `postgres`
   - **Password**: your database password

## 2. Apply the Schema
Run [backend/src/main/resources/db/schema.sql](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/db/schema.sql) followed by [backend/src/main/resources/db/supabase_schema.sql](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/backend/src/main/resources/db/supabase_schema.sql) in the **Supabase SQL Editor** (or let Hibernate `ddl-auto: update` create/update tables automatically).

## 3. Configure Environment Variables (Backend-Only)
Never expose Supabase credentials to React (`VITE_*`). Set them only for the Spring Boot backend:

```powershell
$env:SPRING_PROFILES_ACTIVE="supabase"
$env:SUPABASE_DB_HOST="db.<your-project-ref>.supabase.co"
$env:SUPABASE_DB_PORT="5432"
$env:SUPABASE_DB_NAME="postgres"
$env:SUPABASE_DB_USERNAME="postgres"
$env:SUPABASE_DB_PASSWORD="<your-supabase-db-password>"
$env:SUPABASE_DB_SSLMODE="require"
```

## 4. Start the Backend with Supabase
```powershell
java -Xms64m -Xmx256m -jar backend/target/adoud-backend-1.0.0.jar --spring.profiles.active=supabase
```
