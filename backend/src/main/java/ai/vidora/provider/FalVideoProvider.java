package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FalVideoProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;
    private final WebClient webClient;

    public FalVideoProvider(VidoraProperties properties) {
        this.properties = properties;
        this.webClient = WebClient.builder()
                .baseUrl("https://queue.fal.run")
                .build();
    }

    @Override
    public String getProviderId() {
        return "fal";
    }

    @Override
    public String getDisplayName() {
        return "fal.ai Video Inference";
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
                List.of(4, 5, 8),
                List.of("480p", "720p"),
                List.of("subtle", "moderate", "dynamic")
        );
    }

    @Override
    public boolean isConfigured() {
        String key = properties.getAi().getFal().getApiKey();
        return key != null && !key.isBlank();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (!isConfigured()) {
            return new ProviderModels.HealthStatus(false, "FAL_KEY is not configured.");
        }
        return new ProviderModels.HealthStatus(true, "fal.ai API credentials configured.");
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("AI_PROVIDER_NOT_CONFIGURED", "FAL_KEY is not configured.");
        }
        String endpoint = command.imageToVideo()
                ? properties.getAi().getFal().getI2vEndpoint()
                : properties.getAi().getFal().getT2vEndpoint();

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("prompt", command.prompt());
        input.put("aspect_ratio", command.aspectRatio());
        if (command.imageToVideo() && command.sourceImageSignedUrl() != null) {
            input.put("image_url", command.sourceImageSignedUrl());
        }

        Map<String, Object> res;
        try {
            res = webClient.post()
                    .uri("/" + endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Key " + properties.getAi().getFal().getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(input)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
        } catch (WebClientResponseException ex) {
            String detail = ex.getResponseBodyAsString();
            throw new ApiException(
                    ex.getStatusCode().is4xxClientError() ? HttpStatus.BAD_REQUEST : HttpStatus.BAD_GATEWAY,
                    "PROVIDER_REJECTED",
                    "fal.ai rejected request (" + ex.getStatusCode().value() + "): " + detail
            );
        }

        if (res == null || res.get("request_id") == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "fal.ai did not return request_id.");
        }
        String requestId = endpoint + "::" + res.get("request_id");
        return new ProviderModels.SubmissionResult(requestId, "Queued on fal.ai inference cluster");
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        String[] parts = providerJobId.split("::", 2);
        if (parts.length != 2) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Invalid job token", null, "Malformed fal job ID");
        }
        String endpoint = parts[0];
        String reqId = parts[1];

        Map<String, Object> statusRes = webClient.get()
                .uri("/" + endpoint + "/requests/" + reqId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Key " + properties.getAi().getFal().getApiKey())
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (statusRes == null) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Empty status", null, "Empty fal.ai status");
        }
        String status = String.valueOf(statusRes.get("status"));
        return switch (status) {
            case "IN_QUEUE" -> new ProviderModels.PollResult(ProviderModels.RemoteState.QUEUED, 20, "Waiting in fal.ai GPU queue...", null, null);
            case "IN_PROGRESS" -> new ProviderModels.PollResult(ProviderModels.RemoteState.PROCESSING, 60, "Synthesizing video on fal.ai...", null, null);
            case "COMPLETED" -> {
                Map<String, Object> resultRes = webClient.get()
                        .uri("/" + endpoint + "/requests/" + reqId)
                        .header(HttpHeaders.AUTHORIZATION, "Key " + properties.getAi().getFal().getApiKey())
                        .retrieve()
                        .bodyToMono(Map.class)
                        .block();
                String videoUrl = extractVideoUrl(resultRes);
                if (videoUrl == null) {
                    yield new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Missing video output", null, "fal.ai result missing video url");
                }
                yield new ProviderModels.PollResult(ProviderModels.RemoteState.COMPLETED, 80, "fal.ai synthesis complete", videoUrl, null);
            }
            default -> new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "fal.ai error", null, "Status: " + status);
        };
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        byte[] bytes = WebClient.create().get().uri(outputVideoUrl).retrieve().bodyToMono(byte[].class).block();
        if (bytes == null || bytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_DOWNLOAD_FAILED", "Empty fal.ai output.");
        }
        try {
            Files.createDirectories(destinationFile.getParent());
            Files.write(destinationFile, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to save fal.ai output.");
        }
    }

    @SuppressWarnings("unchecked")
    private String extractVideoUrl(Map<String, Object> result) {
        if (result == null) return null;
        Object video = result.get("video");
        if (video instanceof Map<?, ?> map && map.get("url") != null) {
            return String.valueOf(map.get("url"));
        }
        return null;
    }
}
