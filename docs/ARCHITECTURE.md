# VIDORA AI — System Architecture

## 1. High-Level Overview

```
Browser (React + Vite + Tailwind + Supabase JS)
   │
   ├── Auth (Sign up / Sign in / Reset) ──▶ Supabase Auth (JWT issued)
   │
   └── REST + SSE (Bearer JWT) ───────────▶ Java 21 Spring Boot Backend (:8080)
                                               ├── Spring Security (HS256 / JWKS JWT verification)
                                               ├── Quota & Rate-Limit Enforcement
                                               ├── Durable DB Job Queue (GenerationWorkerEngine)
                                               ├── SSE Progress Hub (JobEventHub)
                                               ├── Pluggable AI Providers (VideoGenerationProvider)
                                               │      ├── ReplicateVideoProvider
                                               │      ├── RunwayVideoProvider
                                               │      ├── FalVideoProvider
                                               │      ├── OpenSourceHttpProvider
                                               │      └── DemoVideoProvider (dev-only FFmpeg sample)
                                               ├── Supabase PostgreSQL (JPA)
                                               ├── Private Supabase Storage (Signed URLs)
                                               └── FFmpeg Orchestration ──▶ Isolated Worker (:8081)
                                                                              └── ffmpeg / ffprobe (ProcessBuilder)
```

## 2. Pluggable AI Provider Layer
`VideoGenerationProvider` defines capability discovery (`supportedStyles`, `supportedAspectRatios`, `supportedDurations`, `supportedQualities`, `supportedMotions`), credential checks (`isConfigured`), `healthCheck`, `submit`, `pollStatus`, and `downloadOutput`.

Business logic in `GenerationService` and `GenerationWorkerEngine` only calls `ProviderRegistry` and `VideoGenerationProvider`.
- **No Fake AI Output**: When no external AI provider credentials exist, `/api/providers` reports `externalProviderConfigured: false`, and generation requests fail clearly with `503 AI_PROVIDER_NOT_CONFIGURED`.
- **Development Demo Mode**: Only active when `SPRING_PROFILES_ACTIVE != prod` AND `VIDORA_DEMO_MODE_ENABLED=true`. It is visibly badged in both API payloads (`demoMode: true`, `demoOutput: true`) and UI players.

## 3. Durable Async Generation Engine
- Requests include an `Idempotency-Key` enforced by a database unique constraint `(user_id, idempotency_key)`.
- `GenerationWorkerEngine` polls `QUEUED` jobs, performs an atomic conditional update (`claimQueuedJob`), and runs execution on `generationExecutor`.
- States: `QUEUED -> PROCESSING -> RENDERING -> COMPLETED | FAILED | CANCELLED`.
- Exponential backoff retries up to `max_attempts`, startup orphan recovery, and timeout enforcement prevent stuck jobs.
- Real-time updates are pushed over Server-Sent Events (`/api/jobs/{id}/stream`).

## 4. Isolated FFmpeg Worker
`FfmpegMediaProcessingService` delegates media tasks over internal HTTP (`X-Worker-Secret`) to the `worker/` container (or local FFmpeg in dev):
- No shell invocation (`ProcessBuilder` with fixed argument lists).
- Execution timeouts (`VIDORA_FFMPEG_TIMEOUT_SECONDS`), output size caps (`-fs`), and guaranteed temp-directory cleanup.
