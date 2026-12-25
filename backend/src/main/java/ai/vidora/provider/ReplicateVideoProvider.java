package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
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

@Slf4j
@Component
public class ReplicateVideoProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;
    private final WebClient webClient;

    public ReplicateVideoProvider(VidoraProperties properties) {
        this.properties = properties;
        this.webClient = WebClient.builder()
                .baseUrl("https://api.replicate.com/v1")
                .codecs(c -> c.defaultCodecs().maxInMemorySize(100 * 1024 * 1024))
                .build();
    }

    @Override
    public String getProviderId() {
        return "replicate";
    }

    @Override
    public String getDisplayName() {
        return "Replicate Video Models";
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
        String token = properties.getAi().getReplicate().getApiToken();
        return token != null && !token.isBlank();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (!isConfigured()) {
            return new ProviderModels.HealthStatus(false, "REPLICATE_API_TOKEN is not configured.");
        }
        try {
            webClient.get()
                    .uri("/account")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAi().getReplicate().getApiToken())
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            return new ProviderModels.HealthStatus(true, "Connected to Replicate API.");
        } catch (Exception ex) {
            return new ProviderModels.HealthStatus(false, "Replicate connectivity check failed: " + ex.getMessage());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("AI_PROVIDER_NOT_CONFIGURED", "Replicate API token is not configured.");
        }
        String model = command.imageToVideo()
                ? properties.getAi().getReplicate().getI2vModel()
                : properties.getAi().getReplicate().getT2vModel();

        Map<String, Object> input = new LinkedHashMap<>();
        String styledPrompt = command.style() != null
                ? command.prompt() + ", " + command.style() + " visual style"
                : command.prompt();
        input.put("prompt", styledPrompt);
        input.put("aspect_ratio", command.aspectRatio());
        if (command.imageToVideo() && command.sourceImageSignedUrl() != null) {
            input.put("image", command.sourceImageSignedUrl());
        }

        Map<String, Object> body = Map.of("input", input);
        Map<String, Object> response;
        try {
            response = webClient.post()
                    .uri("/models/{owner}/{name}/predictions", splitOwner(model), splitName(model))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAi().getReplicate().getApiToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
        } catch (WebClientResponseException ex) {
            String detail = ex.getResponseBodyAsString();
            throw new ApiException(
                    ex.getStatusCode().is4xxClientError() ? HttpStatus.BAD_REQUEST : HttpStatus.BAD_GATEWAY,
                    "PROVIDER_REJECTED",
                    "Replicate rejected request (" + ex.getStatusCode().value() + "): " + detail
            );
        }

        if (response == null || response.get("id") == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "Replicate did not return a prediction ID.");
        }
        return new ProviderModels.SubmissionResult(String.valueOf(response.get("id")), "Submitted to Replicate inference queue");
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        Map<String, Object> response = webClient.get()
                .uri("/predictions/{id}", providerJobId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAi().getReplicate().getApiToken())
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (response == null) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Empty response from Replicate", null, "Empty provider response");
        }
        String status = String.valueOf(response.get("status"));
        return switch (status) {
            case "starting" -> new ProviderModels.PollResult(ProviderModels.RemoteState.QUEUED, 15, "Warming up Replicate GPU worker...", null, null);
            case "processing" -> new ProviderModels.PollResult(ProviderModels.RemoteState.PROCESSING, 55, "Generating video frames on Replicate...", null, null);
            case "succeeded" -> {
                String url = extractOutputUrl(response.get("output"));
                if (url == null) {
                    yield new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Missing output URL", null, "Provider succeeded without output URL");
                }
                yield new ProviderModels.PollResult(ProviderModels.RemoteState.COMPLETED, 80, "AI frames ready, preparing post-processing", url, null);
            }
            default -> new ProviderModels.PollResult(
                    ProviderModels.RemoteState.FAILED,
                    0,
                    "Provider generation failed",
                    null,
                    String.valueOf(response.getOrDefault("error", "Replicate prediction ended with status: " + status))
            );
        };
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        byte[] bytes = WebClient.create().get()
                .uri(outputVideoUrl)
                .retrieve()
                .bodyToMono(byte[].class)
                .block();
        if (bytes == null || bytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_DOWNLOAD_FAILED", "Downloaded video output was empty.");
        }
        try {
            Files.createDirectories(destinationFile.getParent());
            Files.write(destinationFile, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to save provider output.");
        }
    }

    private String splitOwner(String model) {
        String[] parts = model.split("/", 2);
        return parts.length == 2 ? parts[0] : "wan-video";
    }

    private String splitName(String model) {
        String[] parts = model.split("/", 2);
        return parts.length == 2 ? parts[1] : model;
    }

    private String extractOutputUrl(Object output) {
        if (output instanceof String s && !s.isBlank()) {
            return s;
        }
        if (output instanceof List<?> list && !list.isEmpty()) {
            return String.valueOf(list.get(0));
        }
        return null;
    }
}
