package ai.vidora.service;

import ai.vidora.domain.AdminSetting;
import ai.vidora.repository.AdminSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminSettingsService {

    private static final Map<String, String> DEFAULTS = Map.of(
            "default_daily_t2v_limit", "5",
            "default_daily_i2v_limit", "5",
            "default_max_concurrent_jobs", "2",
            "default_max_storage_bytes", "524288000",
            "asset_retention_days", "14",
            "registration_enabled", "true",
            "active_ai_provider", "auto",
            "maintenance_mode", "false"
    );

    private final AdminSettingRepository repository;

    public AdminSettingsService(AdminSettingRepository repository) {
        this.repository = repository;
    }

    public int getInt(String key, int fallback) {
        return repository.findById(key)
                .map(s -> {
                    try {
                        return Integer.parseInt(s.getSettingValue().trim());
                    } catch (NumberFormatException ex) {
                        return fallback;
                    }
                })
                .orElseGet(() -> Integer.parseInt(DEFAULTS.getOrDefault(key, String.valueOf(fallback))));
    }

    public long getLong(String key, long fallback) {
        return repository.findById(key)
                .map(s -> {
                    try {
                        return Long.parseLong(s.getSettingValue().trim());
                    } catch (NumberFormatException ex) {
                        return fallback;
                    }
                })
                .orElseGet(() -> Long.parseLong(DEFAULTS.getOrDefault(key, String.valueOf(fallback))));
    }

    public boolean getBoolean(String key, boolean fallback) {
        return repository.findById(key)
                .map(s -> Boolean.parseBoolean(s.getSettingValue().trim()))
                .orElseGet(() -> Boolean.parseBoolean(DEFAULTS.getOrDefault(key, String.valueOf(fallback))));
    }

    public String getString(String key, String fallback) {
        return repository.findById(key)
                .map(AdminSetting::getSettingValue)
                .orElseGet(() -> DEFAULTS.getOrDefault(key, fallback));
    }

    public List<AdminSetting> listAll() {
        Map<String, AdminSetting> merged = new LinkedHashMap<>();
        DEFAULTS.forEach((k, v) -> {
            AdminSetting s = new AdminSetting();
            s.setSettingKey(k);
            s.setSettingValue(v);
            s.setDescription("System default setting");
            merged.put(k, s);
        });
        for (AdminSetting existing : repository.findAll()) {
            merged.put(existing.getSettingKey(), existing);
        }
        return List.copyOf(merged.values());
    }

    @Transactional
    public AdminSetting upsert(String key, String value, UUID adminUserId) {
        AdminSetting setting = repository.findById(key).orElseGet(() -> {
            AdminSetting s = new AdminSetting();
            s.setSettingKey(key);
            return s;
        });
        setting.setSettingValue(value.trim());
        setting.setUpdatedBy(adminUserId);
        return repository.save(setting);
    }
}
