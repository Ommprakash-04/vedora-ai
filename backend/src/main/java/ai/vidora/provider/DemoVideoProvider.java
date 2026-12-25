package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import ai.vidora.service.media.MediaProcessingService;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DEVELOPMENT-ONLY DEMO PROVIDER.
 * Strictly disabled in production profiles. Never pretends to be real AI generation:
 * uses FFmpeg to render a clearly-labelled sample preview video so developers can test
 * the end-to-end queue, SSE progress stream, FFmpeg worker, private storage, and UI player
 * when no external AI video API key is configured.
 */
@Component
public class DemoVideoProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;
    private final Environment environment;
    private final MediaProcessingService mediaProcessingService;
    private final Map<String, ProviderModels.GenerationCommand> demoJobs = new ConcurrentHashMap<>();

    public DemoVideoProvider(
            VidoraProperties properties,
            Environment environment,
            MediaProcessingService mediaProcessingService
    ) {
        this.properties = properties;
        this.environment = environment;
        this.mediaProcessingService = mediaProcessingService;
    }

    @Override
    public String getProviderId() {
        return "demo";
    }

    @Override
    public String getDisplayName() {
        return "Development Demo Renderer (Non-AI Sample)";
    }

    @Override
    public ProviderModels.Capabilities getCapabilities() {
        return new ProviderModels.Capabilities(
                getProviderId(),
                getDisplayName(),
                true,
                true,
                true,
                List.of("cinematic", "realistic", "anime", "cartoon"),
                List.of("16:9", "9:16", "1:1"),
                List.of(4, 5, 8),
                List.of("480p", "720p"),
                List.of("subtle", "moderate", "dynamic")
        );
    }

    @Override
    public boolean isConfigured() {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            return false;
        }
        return properties.getAi().isDemoModeEnabled();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            return new ProviderModels.HealthStatus(false, "Demo mode is permanently disabled in production.");
        }
        if (!properties.getAi().isDemoModeEnabled()) {
            return new ProviderModels.HealthStatus(false, "Development demo mode is disabled.");
        }
        boolean ffmpegReady = mediaProcessingService.isHealthy();
        return ffmpegReady
                ? new ProviderModels.HealthStatus(true, "Development demo renderer ready (FFmpeg available).")
                : new ProviderModels.HealthStatus(false, "FFmpeg worker/binary unavailable for demo sample rendering.");
    }

    @Override
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("DEMO_MODE_DISABLED", "Development demo mode is not enabled.");
        }
        if (!mediaProcessingService.isHealthy()) {
            throw ApiException.serviceUnavailable(
                    "FFMPEG_UNAVAILABLE",
                    "FFmpeg binary/worker is not reachable to render the development demo sample."
            );
        }
        String demoJobId = "demo-" + UUID.randomUUID();
        demoJobs.put(demoJobId, command);
        return new ProviderModels.SubmissionResult(demoJobId, "Development Demo Mode: rendering non-AI sample clip via FFmpeg");
    }

    @Override
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        if (!demoJobs.containsKey(providerJobId)) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Demo job missing", null, "Unknown demo job");
        }
        return new ProviderModels.PollResult(
                ProviderModels.RemoteState.COMPLETED,
                75,
                "Development Demo Mode: sample asset ready for FFmpeg packaging",
                "demo://" + providerJobId,
                null
        );
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        String demoJobId = outputVideoUrl.replace("demo://", "");
        ProviderModels.GenerationCommand cmd = demoJobs.remove(demoJobId);
        if (cmd == null) {
            throw ApiException.badRequest("DEMO_JOB_EXPIRED", "Demo job context expired.");
        }
        mediaProcessingService.renderDemoSampleVideo(
                cmd.aspectRatio(),
                cmd.quality(),
                cmd.durationSeconds(),
                cmd.sourceImageBytes(),
                destinationFile
        );
    }
}
