# VIDORA AI — Troubleshooting Guide

### 1. `503 AI_PROVIDER_NOT_CONFIGURED` when generating video
- **Cause**: No external AI provider token is set (`REPLICATE_API_TOKEN`, `RUNWAY_API_KEY`, `FAL_KEY`, or `VIDORA_OPENSOURCE_ENDPOINT`).
- **Fix**: Add valid provider credentials in `.env` and restart `backend`, or in local development enable the **Dev Demo Mode (Non-AI)** toggle (`VIDORA_DEMO_MODE_ENABLED=true` with `SPRING_PROFILES_ACTIVE=dev`).

### 2. `FFMPEG_UNAVAILABLE` in local development
- **Cause**: `VIDORA_FFMPEG_MODE=local` is active, but `ffmpeg` / `ffprobe` are not installed on your local machine `PATH`.
- **Fix**: Install FFmpeg locally or run the `worker` container via Docker (`VIDORA_FFMPEG_MODE=worker`).

### 3. `401 Unauthorized` on API calls after login
- **Cause**: `SUPABASE_JWT_SECRET` or `SUPABASE_URL` in `backend/.env` does not match your Supabase project, or the session expired.
- **Fix**: Verify `SUPABASE_JWT_SECRET` (from Supabase Project Settings -> API -> JWT Secret) and ensure `SUPABASE_URL` matches `VITE_SUPABASE_URL`.

### 4. SSE live progress does not update behind Nginx
- **Cause**: Proxy buffering enabled.
- **Fix**: Ensure `proxy_buffering off;` and `proxy_cache off;` are active in `docker/nginx.conf`.
