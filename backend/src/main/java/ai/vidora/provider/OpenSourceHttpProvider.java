package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter for self-hosted open-source video inference gateways (e.g., ComfyUI / CogVideoX / Wan2.1 HTTP API).
 */
@Component
public class OpenSourceHttpProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;

    public OpenSourceHttpProvider(VidoraProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getProviderId() {
        return "opensource";
    }

    @Override
    public String getDisplayName() {
        return "Self-Hosted Open-Source Gateway";
    }

    @Override
    public ProviderModels.Capabilities getCapabilities() {
        return new ProviderModels.Capabilities(
                getProviderId(),
                getDisplayName(),
                false,
                true,
                true,
                List.of("cinematic", "realistic", "anime", "cartoon"),
                List.of("16:9", "9:16", "1:1"),
                List.of(4, 5, 8, 10),
                List.of("480p", "720p", "1080p"),
                List.of("subtle", "moderate", "dynamic")
        );
    }

    @Override
    public boolean isConfigured() {
        String endpoint = properties.getAi().getOpensource().getEndpoint();
        return endpoint != null && !endpoint.isBlank();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (!isConfigured()) {
            return new ProviderModels.HealthStatus(false, "VIDORA_OPENSOURCE_ENDPOINT is not configured.");
        }
        try {
            client().get().uri("/health").retrieve().toBodilessEntity().block();
            return new ProviderModels.HealthStatus(true, "Self-hosted inference gateway healthy.");
        } catch (Exception ex) {
            return new ProviderModels.HealthStatus(false, "Open-source gateway unreachable: " + ex.getMessage());
        }
    }

    private WebClient client() {
        WebClient.Builder b = WebClient.builder().baseUrl(properties.getAi().getOpensource().getEndpoint());
        String key = properties.getAi().getOpensource().getApiKey();
        if (key != null && !key.isBlank()) {
            b.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + key);
        }
        return b.build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("AI_PROVIDER_NOT_CONFIGURED", "Open-source inference endpoint is not configured.");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("mode", command.imageToVideo() ? "image_to_video" : "text_to_video");
        payload.put("prompt", command.prompt());
        payload.put("style", command.style());
        payload.put("aspectRatio", command.aspectRatio());
        payload.put("durationSeconds", command.durationSeconds());
        payload.put("quality", command.quality());
        if (command.sourceImageSignedUrl() != null) {
            payload.put("imageUrl", command.sourceImageSignedUrl());
        }

        Map<String, Object> res = client().post()
                .uri("/v1/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (res == null || res.get("jobId") == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "Open-source gateway did not return jobId.");
        }
        return new ProviderModels.SubmissionResult(String.valueOf(res.get("jobId")), "Queued on self-hosted GPU node");
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        Map<String, Object> res = client().get()
                .uri("/v1/jobs/{id}", providerJobId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
        if (res == null) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "No response", null, "Gateway timeout");
        }
        String state = String.valueOf(res.getOrDefault("status", "FAILED"));
        return switch (state.toUpperCase()) {
            case "QUEUED" -> new ProviderModels.PollResult(ProviderModels.RemoteState.QUEUED, 20, "Queued on self-hosted node...", null, null);
            case "PROCESSING" -> new ProviderModels.PollResult(ProviderModels.RemoteState.PROCESSING, 60, "Running open-source diffusion model...", null, null);
            case "COMPLETED" -> new ProviderModels.PollResult(ProviderModels.RemoteState.COMPLETED, 80, "Inference completed", String.valueOf(res.get("outputUrl")), null);
            default -> new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Inference failed", null, String.valueOf(res.get("error")));
        };
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        byte[] bytes = client().get().uri(outputVideoUrl).retrieve().bodyToMono(byte[].class).block();
        if (bytes == null || bytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_DOWNLOAD_FAILED", "Empty output from gateway.");
        }
        try {
            Files.createDirectories(destinationFile.getParent());
            Files.write(destinationFile, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to save output.");
        }
    }
}
