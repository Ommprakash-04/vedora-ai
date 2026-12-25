# VIDORA AI — Database Schema & Supabase Setup

## 1. Tables

1. **`profiles`**: User identity synced from verified Supabase Auth UUID (`id`), email, full name, `role` (`USER` | `ADMIN`), `status` (`ACTIVE` | `SUSPENDED`), `email_verified`, timestamps.
2. **`projects`**: Creator video projects owned by `user_id`, tracking `project_type`, `latest_status`, and `thumbnail_storage_path`.
3. **`uploaded_assets`**: Metadata for uploaded reference images (`image/jpeg`, `image/png`, `image/webp`) stored in private bucket `vidora-assets`, including `sha256_checksum` and `retention_expires_at`.
4. **`generation_jobs`**: Durable async job queue with `(user_id, idempotency_key)` uniqueness, `provider_id`, `provider_job_id`, `status`, `progress_percent`, `attempt_count`, `locked_by`, `timeout_at`, and error telemetry.
5. **`generated_videos`**: Completed MP4 metadata (`storage_path`, `thumbnail_storage_path`, `duration_seconds`, `width`, `height`, `file_size_bytes`, `is_demo_output`).
6. **`user_quotas`**: Per-user `daily_t2v_limit`, `daily_i2v_limit`, `max_concurrent_jobs`, `max_storage_bytes`, `used_storage_bytes`.
7. **`usage_records`**: Auditable daily ledger of generation and storage delta events.
8. **`admin_settings`**: Key-value platform configuration (`default_daily_t2v_limit`, `maintenance_mode`, etc.).

## 2. Supabase Setup Instructions

1. Create a new Supabase project.
2. Open **SQL Editor** and execute the migrations in exact order:
   - `database/migrations/001_initial_schema.sql`
   - `database/migrations/002_rls_policies.sql`
   - `database/migrations/003_functions_triggers.sql`
   - `database/migrations/004_seed_defaults.sql`
3. Verify under **Storage** that the private bucket `vidora-assets` exists (`public = false`).
4. Copy your project values from **Project Settings -> API & Database**:
   - `SUPABASE_URL` & `VITE_SUPABASE_URL`
   - `SUPABASE_ANON_KEY` & `VITE_SUPABASE_ANON_KEY`
   - `SUPABASE_SERVICE_ROLE_KEY` (backend only!)
   - `SUPABASE_JWT_SECRET` (backend only!)
   - `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` (backend only!)
5. Promote your first admin account via SQL Editor:
   ```sql
   UPDATE public.profiles SET role = 'ADMIN' WHERE email = 'your-admin@example.com';
   ```
