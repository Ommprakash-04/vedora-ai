package ai.vidora.provider;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adapter for Hugging Face Inference Providers Router (supports free-tier HF_TOKEN monthly credits).
 */
@Component
public class HuggingFaceVideoProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;
    private final Map<String, byte[]> completedPayloads = new ConcurrentHashMap<>();
    private final Map<String, String> completedUrls = new ConcurrentHashMap<>();

    public HuggingFaceVideoProvider(VidoraProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder()
                .baseUrl("https://router.huggingface.co")
                .codecs(c -> c.defaultCodecs().maxInMemorySize(150 * 1024 * 1024))
                .build();
    }

    @Override
    public String getProviderId() {
        return "huggingface";
    }

    @Override
    public String getDisplayName() {
        return "Hugging Face Inference Providers (Free Tier)";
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
        String token = properties.getAi().getHuggingface().getApiToken();
        return token != null && !token.isBlank();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (!isConfigured()) {
            return new ProviderModels.HealthStatus(false, "HF_TOKEN is not configured.");
        }
        return new ProviderModels.HealthStatus(true, "Hugging Face Inference token configured.");
    }

    @Override
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("AI_PROVIDER_NOT_CONFIGURED", "HF_TOKEN is not configured.");
        }
        String endpoint = command.imageToVideo()
                ? properties.getAi().getHuggingface().getI2vEndpoint()
                : properties.getAi().getHuggingface().getT2vEndpoint();

        String styledPrompt = command.style() != null
                ? command.prompt() + ", " + command.style() + " style"
                : command.prompt();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prompt", styledPrompt);
        body.put("aspect_ratio", command.aspectRatio());
        if (command.imageToVideo()) {
            if (command.sourceImageSignedUrl() != null) {
                body.put("image_url", command.sourceImageSignedUrl());
            } else if (command.sourceImageBytes() != null) {
                String mime = command.sourceImageMimeType() != null ? command.sourceImageMimeType() : "image/png";
                body.put("image_url", "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(command.sourceImageBytes()));
            }
        }

        try {
            var entity = webClient.post()
                    .uri("/" + endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAi().getHuggingface().getApiToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .toEntity(byte[].class)
                    .block();

            String jobToken = "hf-" + UUID.randomUUID();
            byte[] raw = entity != null ? entity.getBody() : null;
            if (raw != null && raw.length > 0 && raw[0] == '{') {
                String json = new String(raw);
                String extractedUrl = extractJsonUrl(json);
                if (extractedUrl == null) {
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "Unexpected Hugging Face response: " + json);
                }
                completedUrls.put(jobToken, extractedUrl);
            } else if (raw != null && raw.length > 0) {
                completedPayloads.put(jobToken, raw);
            } else {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "Empty response from Hugging Face.");
            }
            return new ProviderModels.SubmissionResult(jobToken, "Generated via Hugging Face Inference Providers");
        } catch (WebClientResponseException ex) {
            throw new ApiException(
                    ex.getStatusCode().is4xxClientError() ? HttpStatus.BAD_REQUEST : HttpStatus.BAD_GATEWAY,
                    "PROVIDER_REJECTED",
                    "Hugging Face rejected request (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString()
            );
        }
    }

    @Override
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        if (completedPayloads.containsKey(providerJobId) || completedUrls.containsKey(providerJobId)) {
            return new ProviderModels.PollResult(
                    ProviderModels.RemoteState.COMPLETED,
                    80,
                    "Hugging Face video ready for FFmpeg mastering",
                    "hf://" + providerJobId,
                    null
            );
        }
        return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Missing HF payload", null, "Job payload missing");
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        String token = outputVideoUrl.replace("hf://", "");
        byte[] direct = completedPayloads.remove(token);
        String url = completedUrls.remove(token);
        try {
            Files.createDirectories(destinationFile.getParent());
            if (direct != null) {
                Files.write(destinationFile, direct);
                return;
            }
            if (url != null) {
                byte[] downloaded = WebClient.create().get().uri(url).retrieve().bodyToMono(byte[].class).block();
                if (downloaded != null && downloaded.length > 0) {
                    Files.write(destinationFile, downloaded);
                    return;
                }
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_DOWNLOAD_FAILED", "Hugging Face output unavailable.");
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to save Hugging Face video.");
        }
    }

    private String extractJsonUrl(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root.has("video") && root.get("video").has("url")) {
                return root.get("video").get("url").asText();
            }
            if (root.has("url")) {
                return root.get("url").asText();
            }
            return null;
        } catch (Exception ex) {
            return null;
        }
    }
}
