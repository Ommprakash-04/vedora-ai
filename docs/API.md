# VIDORA AI — REST API Reference

All responses follow a consistent envelope:
```json
{
  "success": true,
  "data": {},
  "message": "Optional status message",
  "timestamp": "2026-12-23T16:30:00Z"
}
```
Errors return:
```json
{
  "success": false,
  "code": "ERROR_CODE",
  "message": "Human readable message",
  "fieldErrors": {},
  "requestId": "uuid",
  "timestamp": "2026-12-23T16:30:00Z"
}
```

## Public Endpoints
- `GET /api/health` — Backend, FFmpeg, and provider availability check.
- `GET /api/providers` — Registered AI adapters, capabilities, configuration guidance, and demo availability.
- `GET /api/public/plan-defaults` — Active free-tier quota defaults.
- `GET /api/public/templates` — Curated prompt templates.
- `POST /api/public/contact` — Validated contact submission.

## Authentication & Profile (Bearer Supabase JWT Required)
- `GET /api/auth/me` — Verifies JWT, provisions/loads `profile` + `quota`.
- `GET /api/profile` — Get current user profile.
- `PATCH /api/profile` — Update `fullName` / `avatarUrl`.
- `GET /api/usage?page=0&size=20` — Current quota summary and paginated usage ledger.

## Projects
- `GET /api/projects?search=&type=&status=&sortBy=createdAt&sortDir=desc&page=0&size=12`
- `POST /api/projects`
- `GET /api/projects/{id}` — Full project details including jobs and rendered videos.
- `PATCH /api/projects/{id}` — Rename/update description.
- `DELETE /api/projects/{id}` — Delete project and purge associated storage objects.
- `GET /api/projects/{id}/thumbnail`

## Assets (Image-to-Video Uploads)
- `POST /api/assets/upload` (`multipart/form-data`, `file` field: JPG, PNG, WebP <= 10 MB)
- `GET /api/assets?page=0&size=20`
- `GET /api/assets/{id}/content`
- `DELETE /api/assets/{id}`

## Video Generation & Real-Time Progress
- `POST /api/generation/text-to-video` (supports `Idempotency-Key` header)
- `POST /api/generation/image-to-video` (supports `Idempotency-Key` header)
- `GET /api/jobs?page=0&size=15`
- `GET /api/jobs/{id}`
- `GET /api/jobs/{id}/stream` — Server-Sent Events (`event: job-update`)
- `POST /api/jobs/{id}/cancel`
- `POST /api/jobs/{id}/retry`

## Videos & Secure Downloads
- `GET /api/videos?page=0&size=12`
- `GET /api/videos/{id}/download` — Returns short-lived Supabase signed URL or authenticated stream endpoint.
- `GET /api/videos/{id}/stream?download=false` — Authenticated MP4 stream.
- `GET /api/videos/{id}/thumbnail`

## Admin Endpoints (`ROLE_ADMIN` verified in Spring Security + PostgreSQL)
- `GET /api/admin/analytics`
- `GET /api/admin/users?search=&page=0&size=20`
- `PATCH /api/admin/users/{id}` — Update `role` or `status` (`ACTIVE`/`SUSPENDED`)
- `GET /api/admin/users/{id}/quota`
- `PUT /api/admin/users/{id}/quota`
- `GET /api/admin/jobs?page=0&size=25`
- `GET /api/admin/settings`
- `PUT /api/admin/settings/{key}`
