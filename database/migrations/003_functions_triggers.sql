-- =============================================================================
-- VIDORA AI - Migration 003: Functions & Triggers
-- =============================================================================

-- Automatically update `updated_at` timestamp
CREATE OR REPLACE FUNCTION public.touch_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_profiles_updated ON public.profiles;
CREATE TRIGGER trg_profiles_updated
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.touch_updated_at();

DROP TRIGGER IF EXISTS trg_projects_updated ON public.projects;
CREATE TRIGGER trg_projects_updated
    BEFORE UPDATE ON public.projects
    FOR EACH ROW EXECUTE FUNCTION public.touch_updated_at();

DROP TRIGGER IF EXISTS trg_jobs_updated ON public.generation_jobs;
CREATE TRIGGER trg_jobs_updated
    BEFORE UPDATE ON public.generation_jobs
    FOR EACH ROW EXECUTE FUNCTION public.touch_updated_at();

DROP TRIGGER IF EXISTS trg_quotas_updated ON public.user_quotas;
CREATE TRIGGER trg_quotas_updated
    BEFORE UPDATE ON public.user_quotas
    FOR EACH ROW EXECUTE FUNCTION public.touch_updated_at();

-- Automatically provision profile & free-tier quota on Supabase Auth signup
CREATE OR REPLACE FUNCTION public.handle_new_auth_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    default_t2v INT := 5;
    default_i2v INT := 5;
    default_conc INT := 2;
    default_storage BIGINT := 524288000;
BEGIN
    SELECT COALESCE(NULLIF(setting_value, '')::INT, 5) INTO default_t2v
    FROM public.admin_settings WHERE setting_key = 'default_daily_t2v_limit';

    SELECT COALESCE(NULLIF(setting_value, '')::INT, 5) INTO default_i2v
    FROM public.admin_settings WHERE setting_key = 'default_daily_i2v_limit';

    SELECT COALESCE(NULLIF(setting_value, '')::INT, 2) INTO default_conc
    FROM public.admin_settings WHERE setting_key = 'default_max_concurrent_jobs';

    SELECT COALESCE(NULLIF(setting_value, '')::BIGINT, 524288000) INTO default_storage
    FROM public.admin_settings WHERE setting_key = 'default_max_storage_bytes';

    INSERT INTO public.profiles (id, email, full_name, email_verified)
    VALUES (
        NEW.id,
        NEW.email,
        COALESCE(NEW.raw_user_meta_data->>'full_name', split_part(NEW.email, '@', 1)),
        (NEW.email_confirmed_at IS NOT NULL)
    )
    ON CONFLICT (id) DO UPDATE SET
        email = EXCLUDED.email,
        email_verified = (NEW.email_confirmed_at IS NOT NULL);

    INSERT INTO public.user_quotas (user_id, daily_t2v_limit, daily_i2v_limit, max_concurrent_jobs, max_storage_bytes)
    VALUES (NEW.id, COALESCE(default_t2v, 5), COALESCE(default_i2v, 5), COALESCE(default_conc, 2), COALESCE(default_storage, 524288000))
    ON CONFLICT (user_id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT OR UPDATE OF email_confirmed_at ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_auth_user();
