package ai.vidora.provider;

import java.util.List;

public final class ProviderModels {
    private ProviderModels() {}

    public record Capabilities(
            String id,
            String displayName,
            boolean demoOnly,
            boolean supportsTextToVideo,
            boolean supportsImageToVideo,
            List<String> supportedStyles,
            List<String> supportedAspectRatios,
            List<Integer> supportedDurations,
            List<String> supportedQualities,
            List<String> supportedMotions
    ) {}

    public record GenerationCommand(
            String jobId,
            boolean imageToVideo,
            String prompt,
            String style,
            String aspectRatio,
            int durationSeconds,
            String quality,
            String motionIntensity,
            String sourceImageSignedUrl,
            byte[] sourceImageBytes,
            String sourceImageMimeType
    ) {}

    public record SubmissionResult(
            String providerJobId,
            String initialStageMessage
    ) {}

    public enum RemoteState {
        QUEUED,
        PROCESSING,
        COMPLETED,
        FAILED
    }

    public record PollResult(
            RemoteState state,
            int progressPercent,
            String stageMessage,
            String outputVideoUrl,
            String errorMessage
    ) {}

    public record HealthStatus(
            boolean healthy,
            String message
    ) {}
}
