-- =============================================================================
-- VIDORA AI - Migration 001: Initial Schema
-- Target: Supabase PostgreSQL 15+
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. User Profiles (linked to auth.users.id)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    full_name VARCHAR(120),
    avatar_url TEXT,
    role VARCHAR(20) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    last_active_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_profiles_email ON public.profiles(email);
CREATE INDEX IF NOT EXISTS idx_profiles_role ON public.profiles(role);
CREATE INDEX IF NOT EXISTS idx_profiles_status ON public.profiles(status);

-- 2. Projects
CREATE TABLE IF NOT EXISTS public.projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    description TEXT,
    project_type VARCHAR(30) NOT NULL DEFAULT 'TEXT_TO_VIDEO'
        CHECK (project_type IN ('TEXT_TO_VIDEO', 'IMAGE_TO_VIDEO', 'COMPOSITE')),
    thumbnail_storage_path TEXT,
    latest_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (latest_status IN ('DRAFT', 'QUEUED', 'PROCESSING', 'RENDERING', 'COMPLETED', 'FAILED', 'CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_projects_user_id ON public.projects(user_id);
CREATE INDEX IF NOT EXISTS idx_projects_user_created ON public.projects(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_projects_status ON public.projects(latest_status);

-- 3. Uploaded Assets (private bucket storage paths, never permanent public URLs)
CREATE TABLE IF NOT EXISTS public.uploaded_assets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    storage_bucket VARCHAR(100) NOT NULL DEFAULT 'vidora-assets',
    storage_path TEXT NOT NULL UNIQUE,
    mime_type VARCHAR(80) NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp', 'audio/mpeg', 'audio/wav')),
    file_size_bytes BIGINT NOT NULL CHECK (file_size_bytes > 0 AND file_size_bytes <= 26214400),
    width INT,
    height INT,
    sha256_checksum VARCHAR(64),
    retention_expires_at TIMESTAMPTZ,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_uploaded_assets_user_id ON public.uploaded_assets(user_id);
CREATE INDEX IF NOT EXISTS idx_uploaded_assets_retention ON public.uploaded_assets(retention_expires_at) WHERE deleted_at IS NULL;

-- 4. Generation Jobs (durable queue + state machine)
CREATE TABLE IF NOT EXISTS public.generation_jobs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    project_id UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    source_asset_id UUID REFERENCES public.uploaded_assets(id) ON DELETE SET NULL,
    job_type VARCHAR(30) NOT NULL CHECK (job_type IN ('TEXT_TO_VIDEO', 'IMAGE_TO_VIDEO')),
    provider_id VARCHAR(50) NOT NULL,
    provider_job_id VARCHAR(200),
    is_demo_mode BOOLEAN NOT NULL DEFAULT FALSE,
    prompt TEXT NOT NULL,
    style VARCHAR(40),
    aspect_ratio VARCHAR(10) NOT NULL DEFAULT '16:9' CHECK (aspect_ratio IN ('16:9', '9:16', '1:1')),
    duration_seconds INT NOT NULL DEFAULT 5 CHECK (duration_seconds >= 2 AND duration_seconds <= 30),
    quality VARCHAR(20) NOT NULL DEFAULT '720p' CHECK (quality IN ('480p', '720p', '1080p')),
    motion_intensity VARCHAR(20) CHECK (motion_intensity IN ('subtle', 'moderate', 'dynamic')),
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED'
        CHECK (status IN ('QUEUED', 'PROCESSING', 'RENDERING', 'COMPLETED', 'FAILED', 'CANCELLED')),
    progress_percent INT NOT NULL DEFAULT 0 CHECK (progress_percent >= 0 AND progress_percent <= 100),
    stage_message VARCHAR(255),
    error_code VARCHAR(80),
    error_message TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMPTZ,
    locked_by VARCHAR(100),
    locked_at TIMESTAMPTZ,
    timeout_at TIMESTAMPTZ,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_generation_jobs_user_idempotency UNIQUE (user_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_jobs_user_created ON public.generation_jobs(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_jobs_project ON public.generation_jobs(project_id);
CREATE INDEX IF NOT EXISTS idx_jobs_queue_poll ON public.generation_jobs(status, next_retry_at, created_at)
    WHERE status IN ('QUEUED', 'PROCESSING', 'RENDERING');
CREATE INDEX IF NOT EXISTS idx_jobs_user_active ON public.generation_jobs(user_id, status)
    WHERE status IN ('QUEUED', 'PROCESSING', 'RENDERING');

-- 5. Generated Videos
CREATE TABLE IF NOT EXISTS public.generated_videos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    project_id UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    job_id UUID NOT NULL UNIQUE REFERENCES public.generation_jobs(id) ON DELETE CASCADE,
    storage_bucket VARCHAR(100) NOT NULL DEFAULT 'vidora-assets',
    storage_path TEXT NOT NULL UNIQUE,
    thumbnail_storage_path TEXT,
    mime_type VARCHAR(80) NOT NULL DEFAULT 'video/mp4',
    file_size_bytes BIGINT NOT NULL CHECK (file_size_bytes > 0),
    duration_seconds DOUBLE PRECISION NOT NULL CHECK (duration_seconds > 0),
    width INT NOT NULL,
    height INT NOT NULL,
    aspect_ratio VARCHAR(10) NOT NULL,
    has_audio BOOLEAN NOT NULL DEFAULT FALSE,
    is_demo_output BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_videos_user_created ON public.generated_videos(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_videos_project ON public.generated_videos(project_id);

-- 6. User Quotas
CREATE TABLE IF NOT EXISTS public.user_quotas (
    user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    daily_t2v_limit INT NOT NULL DEFAULT 5 CHECK (daily_t2v_limit >= 0),
    daily_i2v_limit INT NOT NULL DEFAULT 5 CHECK (daily_i2v_limit >= 0),
    max_concurrent_jobs INT NOT NULL DEFAULT 2 CHECK (max_concurrent_jobs >= 1),
    max_storage_bytes BIGINT NOT NULL DEFAULT 524288000 CHECK (max_storage_bytes >= 0),
    used_storage_bytes BIGINT NOT NULL DEFAULT 0 CHECK (used_storage_bytes >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 7. Usage Records (auditable ledger of generation & storage events)
CREATE TABLE IF NOT EXISTS public.usage_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    job_id UUID REFERENCES public.generation_jobs(id) ON DELETE SET NULL,
    usage_type VARCHAR(30) NOT NULL CHECK (usage_type IN ('TEXT_TO_VIDEO', 'IMAGE_TO_VIDEO', 'STORAGE_UPLOAD', 'STORAGE_DELETE', 'FFMPEG_PROCESS')),
    units INT NOT NULL DEFAULT 1,
    bytes_delta BIGINT NOT NULL DEFAULT 0,
    usage_date DATE NOT NULL DEFAULT CURRENT_DATE,
    metadata JSONB DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_usage_user_date_type ON public.usage_records(user_id, usage_date, usage_type);

-- 8. Admin Settings (global platform configuration)
CREATE TABLE IF NOT EXISTS public.admin_settings (
    setting_key VARCHAR(100) PRIMARY KEY,
    setting_value TEXT NOT NULL,
    description TEXT,
    updated_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
