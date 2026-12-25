package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProviderRegistry {

    private final Map<String, VideoGenerationProvider> providersById;
    private final VidoraProperties properties;

    public ProviderRegistry(List<VideoGenerationProvider> providers, VidoraProperties properties) {
        this.providersById = providers.stream()
                .collect(Collectors.toMap(VideoGenerationProvider::getProviderId, Function.identity()));
        this.properties = properties;
    }

    public VideoGenerationProvider resolveForGeneration(String requestedProviderId, boolean requestDemoMode) {
        if (requestDemoMode) {
            VideoGenerationProvider demo = providersById.get("demo");
            if (demo == null || !demo.isConfigured()) {
                throw ApiException.serviceUnavailable(
                        "DEMO_MODE_UNAVAILABLE",
                        "Development demo mode is disabled in this environment. Configure an AI video provider."
                );
            }
            return demo;
        }

        if (requestedProviderId != null && !requestedProviderId.isBlank() && !"auto".equalsIgnoreCase(requestedProviderId)) {
            VideoGenerationProvider explicit = providersById.get(requestedProviderId.toLowerCase());
            if (explicit == null) {
                throw ApiException.badRequest("UNKNOWN_PROVIDER", "Unknown AI video provider: " + requestedProviderId);
            }
            if (!explicit.isConfigured()) {
                throw ApiException.serviceUnavailable(
                        "AI_PROVIDER_NOT_CONFIGURED",
                        "Provider '" + explicit.getDisplayName() + "' is not configured. Add its API credentials in environment variables."
                );
            }
            return explicit;
        }

        String configuredActive = properties.getAi().getActiveProvider();
        if (configuredActive != null && !configuredActive.isBlank()
                && !"none".equalsIgnoreCase(configuredActive)
                && !"auto".equalsIgnoreCase(configuredActive)) {
            VideoGenerationProvider preferred = providersById.get(configuredActive.toLowerCase());
            if (preferred != null && preferred.isConfigured() && !preferred.getCapabilities().demoOnly()) {
                return preferred;
            }
        }

        return providersById.values().stream()
                .filter(p -> !p.getCapabilities().demoOnly() && p.isConfigured())
                .findFirst()
                .orElseThrow(() -> ApiException.serviceUnavailable(
                        "AI_PROVIDER_NOT_CONFIGURED",
                        "No external AI video provider is configured. Set REPLICATE_API_TOKEN, RUNWAY_API_KEY, FAL_KEY, or VIDORA_OPENSOURCE_ENDPOINT on the backend."
                ));
    }

    public VideoGenerationProvider getRequiredProvider(String providerId) {
        VideoGenerationProvider provider = providersById.get(providerId);
        if (provider == null) {
            throw ApiException.badRequest("UNKNOWN_PROVIDER", "Provider not registered: " + providerId);
        }
        return provider;
    }

    public void validateCapabilities(
            VideoGenerationProvider provider,
            boolean imageToVideo,
            String style,
            String aspectRatio,
            int durationSeconds,
            String quality,
            String motionIntensity
    ) {
        ProviderModels.Capabilities caps = provider.getCapabilities();
        if (imageToVideo && !caps.supportsImageToVideo()) {
            throw ApiException.badRequest("UNSUPPORTED_CAPABILITY", caps.displayName() + " does not support Image-to-Video.");
        }
        if (!imageToVideo && !caps.supportsTextToVideo()) {
            throw ApiException.badRequest("UNSUPPORTED_CAPABILITY", caps.displayName() + " does not support Text-to-Video.");
        }
        if (style != null && !caps.supportedStyles().contains(style)) {
            throw ApiException.badRequest("UNSUPPORTED_STYLE", "Style '" + style + "' is not supported by " + caps.displayName());
        }
        if (!caps.supportedAspectRatios().contains(aspectRatio)) {
            throw ApiException.badRequest("UNSUPPORTED_ASPECT_RATIO", "Aspect ratio '" + aspectRatio + "' is not supported by " + caps.displayName());
        }
        if (!caps.supportedDurations().contains(durationSeconds)) {
            throw ApiException.badRequest("UNSUPPORTED_DURATION", "Duration " + durationSeconds + "s is not supported by " + caps.displayName() + ". Supported: " + caps.supportedDurations());
        }
        if (!caps.supportedQualities().contains(quality)) {
            throw ApiException.badRequest("UNSUPPORTED_QUALITY", "Quality '" + quality + "' is not supported by " + caps.displayName());
        }
        if (motionIntensity != null && !caps.supportedMotions().contains(motionIntensity)) {
            throw ApiException.badRequest("UNSUPPORTED_MOTION", "Motion '" + motionIntensity + "' is not supported by " + caps.displayName());
        }
    }

    public ApiDtos.ProvidersOverviewDto getOverview() {
        List<ApiDtos.ProviderCapabilitiesDto> list = providersById.values().stream()
                .map(p -> {
                    ProviderModels.Capabilities c = p.getCapabilities();
                    boolean configured = p.isConfigured();
                    ProviderModels.HealthStatus health = configured
                            ? p.healthCheck()
                            : new ProviderModels.HealthStatus(false, "Credentials not configured");
                    return new ApiDtos.ProviderCapabilitiesDto(
                            c.id(),
                            c.displayName(),
                            configured,
                            health.healthy(),
                            c.demoOnly(),
                            c.supportsTextToVideo(),
                            c.supportsImageToVideo(),
                            c.supportedStyles(),
                            c.supportedAspectRatios(),
                            c.supportedDurations(),
                            c.supportedQualities(),
                            c.supportedMotions(),
                            health.message()
                    );
                })
                .toList();

        String activeReal = providersById.values().stream()
                .filter(p -> !p.getCapabilities().demoOnly() && p.isConfigured())
                .map(VideoGenerationProvider::getProviderId)
                .findFirst()
                .orElse(null);

        boolean demoAvailable = providersById.containsKey("demo") && providersById.get("demo").isConfigured();
        String guidance = activeReal != null
                ? "External AI video generation is active via '" + activeReal + "'."
                : "No external AI video API key is configured. Set REPLICATE_API_TOKEN, RUNWAY_API_KEY, FAL_KEY, or VIDORA_OPENSOURCE_ENDPOINT in backend environment variables to enable real AI video generation.";

        return new ApiDtos.ProvidersOverviewDto(
                activeReal != null,
                demoAvailable,
                activeReal,
                guidance,
                list
        );
    }
}
