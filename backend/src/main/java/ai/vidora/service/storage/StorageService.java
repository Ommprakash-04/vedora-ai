package ai.vidora.service.storage;

import java.nio.file.Path;

public interface StorageService {

    boolean isSupabaseConfigured();

    void uploadBytes(String storagePath, byte[] bytes, String contentType);

    void uploadFile(String storagePath, Path localFile, String contentType);

    byte[] downloadBytes(String storagePath);

    void downloadToFile(String storagePath, Path destination);

    String createSignedDownloadUrl(String storagePath, int ttlSeconds);

    void deleteObject(String storagePath);
}
