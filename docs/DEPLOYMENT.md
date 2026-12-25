# VIDORA AI — Docker & Production Deployment Guide

## 1. Environment Configuration
1. Copy `.env.example` to `.env` in the repository root.
2. Set `SPRING_PROFILES_ACTIVE=prod` and `VIDORA_DEMO_MODE_ENABLED=false`.
3. Provide real values for:
   - `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`
   - `SUPABASE_URL`, `SUPABASE_JWT_SECRET`, `SUPABASE_SERVICE_ROLE_KEY`
   - `VITE_SUPABASE_URL`, `VITE_SUPABASE_ANON_KEY`
   - `VIDORA_WORKER_SHARED_SECRET` (generate a strong 32+ char random secret)
   - At least one AI provider credential (`REPLICATE_API_TOKEN`, `RUNWAY_API_KEY`, `FAL_KEY`, or `VIDORA_OPENSOURCE_ENDPOINT`)

## 2. Build and Launch with Docker Compose
```bash
cd docker
docker compose --env-file ../.env up -d --build
```

Services started:
- `frontend`: Nginx serving the production React SPA on port `3000` and proxying `/api/*` (with SSE buffering disabled) to `backend:8080`.
- `backend`: Java 21 Spring Boot API & async generation engine on port `8080`.
- `worker`: Isolated Java 21 + FFmpeg container on internal network port `8081` with CPU/memory limits and `tmpfs` scratch disk.

## 3. Production Hardening Checklist
- Terminate TLS (HTTPS) in front of Nginx (`frontend`) via Cloudflare, AWS ALB, or Traefik.
- Restrict `CORS_ALLOWED_ORIGINS` to your exact production domain(s).
- Keep `worker` unexposed to the public internet (internal Docker network only).
- Monitor `/api/health` and `/actuator/health`.
