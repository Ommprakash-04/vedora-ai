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

@Component
public class RunwayVideoProvider implements VideoGenerationProvider {

    private final VidoraProperties properties;

    public RunwayVideoProvider(VidoraProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getProviderId() {
        return "runway";
    }

    @Override
    public String getDisplayName() {
        return "Runway ML Gen-3 / Gen-4";
    }

    @Override
    public ProviderModels.Capabilities getCapabilities() {
        return new ProviderModels.Capabilities(
                getProviderId(),
                getDisplayName(),
                false,
                true,
                true,
                List.of("cinematic", "realistic", "anime"),
                List.of("16:9", "9:16"),
                List.of(5, 10),
                List.of("720p", "1080p"),
                List.of("subtle", "moderate", "dynamic")
        );
    }

    @Override
    public boolean isConfigured() {
        String key = properties.getAi().getRunway().getApiKey();
        return key != null && !key.isBlank();
    }

    @Override
    public ProviderModels.HealthStatus healthCheck() {
        if (!isConfigured()) {
            return new ProviderModels.HealthStatus(false, "RUNWAY_API_KEY is not configured.");
        }
        return new ProviderModels.HealthStatus(true, "Runway API credentials configured.");
    }

    private WebClient client() {
        return WebClient.builder()
                .baseUrl(properties.getAi().getRunway().getBaseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAi().getRunway().getApiKey())
                .defaultHeader("X-Runway-Version", "2024-11-06")
                .build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command) {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable("AI_PROVIDER_NOT_CONFIGURED", "Runway API key is not configured.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", command.imageToVideo() ? "gen4_turbo" : "gen3a_turbo");
        body.put("promptText", command.prompt());
        body.put("duration", command.durationSeconds() >= 8 ? 10 : 5);
        body.put("ratio", "9:16".equals(command.aspectRatio()) ? "720:1280" : "1280:720");
        if (command.imageToVideo() && command.sourceImageSignedUrl() != null) {
            body.put("promptImage", command.sourceImageSignedUrl());
        }

        String path = command.imageToVideo() ? "/image_to_video" : "/text_to_video";
        Map<String, Object> res = client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (res == null || res.get("id") == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_SUBMISSION_FAILED", "Runway failed to return a task ID.");
        }
        return new ProviderModels.SubmissionResult(String.valueOf(res.get("id")), "Submitted to Runway render pipeline");
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderModels.PollResult pollStatus(String providerJobId) {
        Map<String, Object> res = client().get()
                .uri("/tasks/{id}", providerJobId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
        if (res == null) {
            return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Empty Runway response", null, "Empty response");
        }
        String status = String.valueOf(res.get("status"));
        return switch (status) {
            case "PENDING", "THROTTLED" -> new ProviderModels.PollResult(ProviderModels.RemoteState.QUEUED, 15, "Queued on Runway...", null, null);
            case "RUNNING" -> new ProviderModels.PollResult(ProviderModels.RemoteState.PROCESSING, 55, "Rendering frames on Runway...", null, null);
            case "SUCCEEDED" -> {
                Object out = res.get("output");
                String url = (out instanceof List<?> l && !l.isEmpty()) ? String.valueOf(l.get(0)) : null;
                if (url == null) {
                    yield new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Missing Runway output", null, "No output URL");
                }
                yield new ProviderModels.PollResult(ProviderModels.RemoteState.COMPLETED, 80, "Runway render finished", url, null);
            }
            default -> new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Runway task failed", null, String.valueOf(res.getOrDefault("failure", status)));
        };
    }

    @Override
    public void downloadOutput(String outputVideoUrl, Path destinationFile) {
        byte[] bytes = WebClient.create().get().uri(outputVideoUrl).retrieve().bodyToMono(byte[].class).block();
        if (bytes == null || bytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PROVIDER_DOWNLOAD_FAILED", "Empty Runway output.");
        }
        try {
            Files.createDirectories(destinationFile.getParent());
            Files.write(destinationFile, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LOCAL_IO_ERROR", "Failed to save Runway video.");
        }
    }
}
