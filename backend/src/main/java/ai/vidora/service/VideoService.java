package ai.vidora.service;

import ai.vidora.config.VidoraProperties;
import ai.vidora.domain.GeneratedVideo;
import ai.vidora.exception.ApiException;
import ai.vidora.repository.GeneratedVideoRepository;
import ai.vidora.service.storage.StorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class VideoService {

    private final GeneratedVideoRepository videoRepository;
    private final StorageService storageService;
    private final VidoraProperties properties;

    public VideoService(
            GeneratedVideoRepository videoRepository,
            StorageService storageService,
            VidoraProperties properties
    ) {
        this.videoRepository = videoRepository;
        this.storageService = storageService;
        this.properties = properties;
    }

    public GeneratedVideo getOwnedVideo(UUID videoId, UUID userId) {
        return videoRepository.findByIdAndUserId(videoId, userId)
                .orElseThrow(() -> ApiException.notFound("Video not found."));
    }

    public Page<GeneratedVideo> listUserVideos(UUID userId, Pageable pageable) {
        return videoRepository.findByUserId(userId, pageable);
    }

    public byte[] loadVideoBytes(UUID videoId, UUID userId) {
        GeneratedVideo video = getOwnedVideo(videoId, userId);
        return storageService.downloadBytes(video.getStoragePath());
    }

    public byte[] loadThumbnailBytes(UUID videoId, UUID userId) {
        GeneratedVideo video = getOwnedVideo(videoId, userId);
        if (video.getThumbnailStoragePath() == null) {
            throw ApiException.notFound("Thumbnail not available for this video.");
        }
        return storageService.downloadBytes(video.getThumbnailStoragePath());
    }

    public Map<String, Object> createSecureDownloadInfo(UUID videoId, UUID userId) {
        GeneratedVideo video = getOwnedVideo(videoId, userId);
        int ttl = properties.getSupabase().getSignedUrlTtlSeconds();
        String signed = storageService.createSignedDownloadUrl(video.getStoragePath(), ttl);
        String downloadUrl = signed != null ? signed : "/api/videos/" + video.getId() + "/stream?download=true";
        return Map.of(
                "videoId", video.getId().toString(),
                "downloadUrl", downloadUrl,
                "signedExternal", signed != null,
                "expiresInSeconds", ttl
        );
    }
}
