package ai.vidora.service.storage;

import ai.vidora.config.VidoraProperties;
import ai.vidora.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Private Storage facade: uses Supabase Storage REST API with service-role key (server-side only)
 * when configured, and falls back to an isolated local storage directory in dev/test when Supabase
 * Storage credentials are absent.
 */
@Slf4j
@Service
public class HybridStorageService implements StorageService {

    private final VidoraProperties properties;
    private final WebClient webClient;

    public HybridStorageService(VidoraProperties properties) {
        this.properties = properties;
        this.webClient = WebClient.builder()
                .codecs(c -> c.defaultCodecs().maxInMemorySize(50 * 1024 * 1024))
                .build();
    }

    @Override
    public boolean isSupabaseConfigured() {
        String url = properties.getSupabase().getUrl();
        String key = properties.getSupabase().getServiceRoleKey();
        return url != null && !url.isBlank()
                && key != null && !key.isBlank()
                && !key.contains("your-supabase");
    }

    @Override
    public void uploadBytes(String storagePath, byte[] bytes, String contentType) {
        String safePath = sanitizePath(storagePath);
        if (isSupabaseConfigured()) {
            String endpoint = baseStorageUrl() + "/object/" + bucket() + "/" + safePath;
            webClient.post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceKey())
                    .header("apikey", serviceKey())
                    .header("x-upsert", "true")
                    .contentType(MediaType.parseMediaType(contentType))
                    .bodyValue(bytes)
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            return;
        }
        try {
            Path target = resolveLocalPath(safePath);
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_WRITE_FAILED", "Failed to store asset.");
        }
    }

    @Override
    public void uploadFile(String storagePath, Path localFile, String contentType) {
        String safePath = sanitizePath(storagePath);
        if (isSupabaseConfigured()) {
            String endpoint = baseStorageUrl() + "/object/" + bucket() + "/" + safePath;
            webClient.post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceKey())
                    .header("apikey", serviceKey())
                    .header("x-upsert", "true")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(BodyInserters.fromResource(new FileSystemResource(localFile)))
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            return;
        }
        try {
            Path target = resolveLocalPath(safePath);
            Files.createDirectories(target.getParent());
            Files.copy(localFile, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_WRITE_FAILED", "Failed to store media file.");
        }
    }

    @Override
    public byte[] downloadBytes(String storagePath) {
        String safePath = sanitizePath(storagePath);
        if (isSupabaseConfigured()) {
            String endpoint = baseStorageUrl() + "/object/authenticated/" + bucket() + "/" + safePath;
            return webClient.get()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceKey())
                    .header("apikey", serviceKey())
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
        }
        try {
            Path target = resolveLocalPath(safePath);
            if (!Files.exists(target)) {
                throw ApiException.notFound("Stored object not found.");
            }
            return Files.readAllBytes(target);
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_READ_FAILED", "Failed to read stored object.");
        }
    }

    @Override
    public void downloadToFile(String storagePath, Path destination) {
        byte[] bytes = downloadBytes(storagePath);
        try {
            Files.createDirectories(destination.getParent());
            Files.write(destination, bytes);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_READ_FAILED", "Failed to materialize file.");
        }
    }

    @Override
    public String createSignedDownloadUrl(String storagePath, int ttlSeconds) {
        String safePath = sanitizePath(storagePath);
        if (!isSupabaseConfigured()) {
            return null;
        }
        String endpoint = baseStorageUrl() + "/object/sign/" + bucket() + "/" + safePath;
        @SuppressWarnings("unchecked")
        Map<String, Object> response = webClient.post()
                .uri(endpoint)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceKey())
                .header("apikey", serviceKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("expiresIn", ttlSeconds))
                .retrieve()
                .bodyToMono(Map.class)
                .block();
        if (response == null || !response.containsKey("signedURL")) {
            return null;
        }
        String signed = String.valueOf(response.get("signedURL"));
        if (signed.startsWith("http")) {
            return signed;
        }
        String cleanUrl = cleanSupabaseUrl();
        return cleanUrl + "/storage/v1" + (signed.startsWith("/") ? signed : "/" + signed);
    }

    @Override
    public void deleteObject(String storagePath) {
        String safePath = sanitizePath(storagePath);
        if (isSupabaseConfigured()) {
            String endpoint = baseStorageUrl() + "/object/" + bucket() + "/" + safePath;
            try {
                webClient.delete()
                        .uri(endpoint)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceKey())
                        .header("apikey", serviceKey())
                        .retrieve()
                        .toBodilessEntity()
                        .block();
            } catch (Exception ex) {
                log.warn("Failed to delete Supabase object {}: {}", safePath, ex.getMessage());
            }
            return;
        }
        try {
            Files.deleteIfExists(resolveLocalPath(safePath));
        } catch (IOException ex) {
            log.warn("Failed to delete local storage object {}: {}", safePath, ex.getMessage());
        }
    }

    private String cleanSupabaseUrl() {
        String u = properties.getSupabase().getUrl();
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    private String baseStorageUrl() {
        return cleanSupabaseUrl() + "/storage/v1";
    }

    private String bucket() {
        return properties.getSupabase().getStorageBucket();
    }

    private String serviceKey() {
        return properties.getSupabase().getServiceRoleKey();
    }

    private Path resolveLocalPath(String safePath) {
        Path root = Paths.get(properties.getStorage().getLocalDevDir()).toAbsolutePath().normalize();
        Path resolved = root.resolve(safePath).normalize();
        if (!resolved.startsWith(root)) {
            throw ApiException.badRequest("INVALID_STORAGE_PATH", "Invalid storage path.");
        }
        return resolved;
    }

    private String sanitizePath(String storagePath) {
        if (storagePath == null || storagePath.isBlank() || storagePath.contains("..")) {
            throw ApiException.badRequest("INVALID_STORAGE_PATH", "Invalid storage path.");
        }
        return storagePath.startsWith("/") ? storagePath.substring(1) : storagePath;
    }
}
