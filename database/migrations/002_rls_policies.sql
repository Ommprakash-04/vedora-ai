-- =============================================================================
-- VIDORA AI - Migration 002: Row Level Security (RLS) Policies
-- =============================================================================

ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.projects ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.uploaded_assets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.generation_jobs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.generated_videos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_quotas ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.usage_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_settings ENABLE ROW LEVEL SECURITY;

-- Helper function to safely check admin role from database (never JWT user-writable metadata)
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = auth.uid() AND role = 'ADMIN' AND status = 'ACTIVE'
    );
$$;

-- Profiles: users read/update own non-privileged fields; admins read all
DROP POLICY IF EXISTS profiles_select_own ON public.profiles;
CREATE POLICY profiles_select_own ON public.profiles
    FOR SELECT USING (auth.uid() = id OR public.is_admin());

DROP POLICY IF EXISTS profiles_update_own ON public.profiles;
CREATE POLICY profiles_update_own ON public.profiles
    FOR UPDATE USING (auth.uid() = id)
    WITH CHECK (
        auth.uid() = id
        AND role = (SELECT role FROM public.profiles WHERE id = auth.uid())
        AND status = (SELECT status FROM public.profiles WHERE id = auth.uid())
    );

-- Projects
DROP POLICY IF EXISTS projects_owner_all ON public.projects;
CREATE POLICY projects_owner_all ON public.projects
    FOR ALL USING (auth.uid() = user_id OR public.is_admin())
    WITH CHECK (auth.uid() = user_id);

-- Uploaded Assets
DROP POLICY IF EXISTS uploaded_assets_owner_all ON public.uploaded_assets;
CREATE POLICY uploaded_assets_owner_all ON public.uploaded_assets
    FOR ALL USING (auth.uid() = user_id OR public.is_admin())
    WITH CHECK (auth.uid() = user_id);

-- Generation Jobs
DROP POLICY IF EXISTS generation_jobs_owner_select ON public.generation_jobs;
CREATE POLICY generation_jobs_owner_select ON public.generation_jobs
    FOR SELECT USING (auth.uid() = user_id OR public.is_admin());

DROP POLICY IF EXISTS generation_jobs_owner_insert ON public.generation_jobs;
CREATE POLICY generation_jobs_owner_insert ON public.generation_jobs
    FOR INSERT WITH CHECK (auth.uid() = user_id);

-- Generated Videos
DROP POLICY IF EXISTS generated_videos_owner_select ON public.generated_videos;
CREATE POLICY generated_videos_owner_select ON public.generated_videos
    FOR SELECT USING (auth.uid() = user_id OR public.is_admin());

-- User Quotas (read own, admin updates)
DROP POLICY IF EXISTS user_quotas_select_own ON public.user_quotas;
CREATE POLICY user_quotas_select_own ON public.user_quotas
    FOR SELECT USING (auth.uid() = user_id OR public.is_admin());

-- Usage Records (read own, backend service role inserts)
DROP POLICY IF EXISTS usage_records_select_own ON public.usage_records;
CREATE POLICY usage_records_select_own ON public.usage_records
    FOR SELECT USING (auth.uid() = user_id OR public.is_admin());

-- Admin Settings (admin read/write only)
DROP POLICY IF EXISTS admin_settings_admin_only ON public.admin_settings;
CREATE POLICY admin_settings_admin_only ON public.admin_settings
    FOR ALL USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- Private Storage Bucket Policies (vidora-assets)
-- Note: Objects are stored under `<user_id>/...`
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'vidora-assets',
    'vidora-assets',
    FALSE,
    262144000,
    ARRAY['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'audio/mpeg', 'audio/wav']
)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS vidora_assets_user_select ON storage.objects;
CREATE POLICY vidora_assets_user_select ON storage.objects
    FOR SELECT TO authenticated
    USING (bucket_id = 'vidora-assets' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS vidora_assets_user_insert ON storage.objects;
CREATE POLICY vidora_assets_user_insert ON storage.objects
    FOR INSERT TO authenticated
    WITH CHECK (bucket_id = 'vidora-assets' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS vidora_assets_user_delete ON storage.objects;
CREATE POLICY vidora_assets_user_delete ON storage.objects
    FOR DELETE TO authenticated
    USING (bucket_id = 'vidora-assets' AND (storage.foldername(name))[1] = auth.uid()::text);
