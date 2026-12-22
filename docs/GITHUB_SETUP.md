# ADOUD — GitHub Setup & Push Guide

## 1. Secret & Artifact Exclusion
[`.gitignore`](file:///c:/Users/Pranesh%20Sivakumar/OneDrive/Desktop/adoud/.gitignore) excludes:
- `.env`, `.env.local`, `.env.*.local`, `*.pem`, `*.key`, `credentials`
- `backend/target/`, `data/`, `*.mv.db`, `*.lock.db`
- `frontend/node_modules/`, `frontend/dist/`
- `.idea/`, `.vscode/`, `localstack-data/`, `postgres-data/`

## 2. Initialize & Push to GitHub
```powershell
git init -b main
git status
git add .
git commit -m "Prepare ADOUD for GitHub and Render deployment"
git remote add origin https://github.com/<your-username>/adoud.git
git push -u origin main
```

Never force-push or commit `.env` files with real AWS or Supabase credentials.
