# VIDORA AI — Security Checklist

- [x] **JWT Verification**: All `/api/**` protected endpoints verify Supabase JWT tokens (`HS256` or `JWKS`) via `SupabaseJwtVerifier` in Spring Security.
- [x] **Identity Derivation**: User ID (`UUID`) is derived exclusively from verified JWT `sub` claims; browser-supplied user IDs or roles are never trusted.
- [x] **Admin RBAC**: Admin role is stored in PostgreSQL `profiles.role` and enforced on `/api/admin/**` via `SecurityConfig` and `@PreAuthorize("hasRole('ADMIN')")`.
- [x] **Secret Isolation**: `SUPABASE_SERVICE_ROLE_KEY`, `SUPABASE_JWT_SECRET`, `VIDORA_WORKER_SHARED_SECRET`, and AI provider keys exist only in backend/worker environment variables—never in `frontend/` or `VITE_*`.
- [x] **Database RLS**: Row Level Security is enabled on all 8 tables in `002_rls_policies.sql`.
- [x] **Private Storage**: `vidora-assets` bucket is private (`public = false`); files are scoped to `<user_id>/...` and delivered only via short-lived signed URLs or owner-verified byte streams.
- [x] **Upload Validation**: `AssetService` validates MIME type, 10 MB size cap, and binary magic bytes (JPEG, PNG, WebP).
- [x] **FFmpeg Command Safety**: Executed via `ProcessBuilder` with explicit argument arrays (no `sh -c` or `cmd.exe`), fixed timeouts, file size bounds, and isolated temp directory cleanup.
- [x] **Rate Limiting & Quotas**: `RateLimitFilter` + `QuotaService` enforce per-minute request limits, daily T2V/I2V caps, concurrent job limits, and storage caps.
