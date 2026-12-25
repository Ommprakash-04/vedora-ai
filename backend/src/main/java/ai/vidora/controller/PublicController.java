package ai.vidora.controller;

import ai.vidora.dto.ApiDtos;
import ai.vidora.provider.ProviderRegistry;
import ai.vidora.service.AdminSettingsService;
import ai.vidora.service.media.MediaProcessingService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api")
public class PublicController {

    private final ProviderRegistry providerRegistry;
    private final MediaProcessingService mediaProcessingService;
    private final AdminSettingsService adminSettingsService;

    public PublicController(
            ProviderRegistry providerRegistry,
            MediaProcessingService mediaProcessingService,
            AdminSettingsService adminSettingsService
    ) {
        this.providerRegistry = providerRegistry;
        this.mediaProcessingService = mediaProcessingService;
        this.adminSettingsService = adminSettingsService;
    }

    @GetMapping("/health")
    public ApiDtos.ApiResponse<Map<String, Object>> health() {
        var overview = providerRegistry.getOverview();
        return ApiDtos.ApiResponse.ok(Map.of(
                "status", "UP",
                "service", "vidora-backend",
                "ffmpegAvailable", mediaProcessingService.isHealthy(),
                "externalAiConfigured", overview.externalProviderConfigured(),
                "demoModeAvailable", overview.demoModeAvailable(),
                "maintenanceMode", adminSettingsService.getBoolean("maintenance_mode", false)
        ));
    }

    @GetMapping("/providers")
    public ApiDtos.ApiResponse<ApiDtos.ProvidersOverviewDto> providers() {
        return ApiDtos.ApiResponse.ok(providerRegistry.getOverview());
    }

    @GetMapping("/public/plan-defaults")
    public ApiDtos.ApiResponse<Map<String, Object>> freePlanDefaults() {
        return ApiDtos.ApiResponse.ok(Map.of(
                "dailyT2vLimit", adminSettingsService.getInt("default_daily_t2v_limit", 5),
                "dailyI2vLimit", adminSettingsService.getInt("default_daily_i2v_limit", 5),
                "maxConcurrentJobs", adminSettingsService.getInt("default_max_concurrent_jobs", 2),
                "maxStorageBytes", adminSettingsService.getLong("default_max_storage_bytes", 524_288_000L),
                "assetRetentionDays", adminSettingsService.getInt("asset_retention_days", 14)
        ));
    }

    @GetMapping("/public/templates")
    public ApiDtos.ApiResponse<List<Map<String, String>>> templates() {
        return ApiDtos.ApiResponse.ok(List.of(
                Map.of(
                        "id", "cyberpunk-rain",
                        "title", "Cyberpunk Neon Rain",
                        "category", "Sci-Fi",
                        "style", "cinematic",
                        "aspectRatio", "16:9",
                        "prompt", "A rain-soaked cyberpunk boulevard at midnight, glowing purple neon signs reflecting on wet asphalt, slow cinematic dolly forward, 4k anamorphic lens"
                ),
                Map.of(
                        "id", "product-reveal",
                        "title", "Luxury Product Orbit",
                        "category", "Commercial",
                        "style", "realistic",
                        "aspectRatio", "1:1",
                        "prompt", "Minimalist obsidian smartwatch rotating in dramatic rim lighting over dark volcanic stone, soft purple volumetric mist, ultra crisp studio macro shot"
                ),
                Map.of(
                        "id", "anime-skyline",
                        "title", "Anime Floating Citadel",
                        "category", "Anime",
                        "style", "anime",
                        "aspectRatio", "9:16",
                        "prompt", "Hand-painted anime sky island drifting above twilight clouds, glowing violet energy crystals, cherry blossoms carried by wind, Makoto Shinkai inspired lighting"
                ),
                Map.of(
                        "id", "cartoon-mascot",
                        "title", "3D Stylized Robot Explorer",
                        "category", "Animation",
                        "style", "cartoon",
                        "aspectRatio", "16:9",
                        "prompt", "Charming small rounded purple-and-silver robot discovering a bioluminescent crystal cave, expressive glowing eyes, Pixar-style soft global illumination"
                )
        ));
    }

    @PostMapping("/public/contact")
    public ApiDtos.ApiResponse<Map<String, String>> submitContact(@Valid @RequestBody ApiDtos.ContactSubmissionRequest req) {
        String ticketId = "VID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Contact submission [{}] from <{}> subject={}", ticketId, req.email(), req.subject());
        return ApiDtos.ApiResponse.ok(
                Map.of("ticketId", ticketId, "status", "RECEIVED"),
                "Thank you for contacting VIDORA AI. Reference ticket: " + ticketId
        );
    }
}
