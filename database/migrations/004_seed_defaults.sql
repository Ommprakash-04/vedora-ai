-- =============================================================================
-- VIDORA AI - Migration 004: Default System Settings
-- =============================================================================

INSERT INTO public.admin_settings (setting_key, setting_value, description)
VALUES
    ('default_daily_t2v_limit', '5', 'Default daily text-to-video generations per free-tier user'),
    ('default_daily_i2v_limit', '5', 'Default daily image-to-video generations per free-tier user'),
    ('default_max_concurrent_jobs', '2', 'Default max simultaneous active jobs per user'),
    ('default_max_storage_bytes', '524288000', 'Default storage quota in bytes (500 MB)'),
    ('asset_retention_days', '14', 'Days before temporary uploaded source assets expire'),
    ('registration_enabled', 'true', 'Allow new user signups'),
    ('active_ai_provider', 'auto', 'Preferred AI video provider ID or auto'),
    ('maintenance_mode', 'false', 'Temporarily pause new generation submissions')
ON CONFLICT (setting_key) DO NOTHING;
