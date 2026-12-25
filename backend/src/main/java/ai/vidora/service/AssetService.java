package ai.vidora.service;

import ai.vidora.domain.Enums;
import ai.vidora.domain.UploadedAsset;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.repository.UploadedAssetRepository;
import ai.vidora.service.storage.StorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class AssetService {

    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final Map<String, String> ALLOWED_IMAGE_EXT = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    private final UploadedAssetRepository assetRepository;
    private final StorageService storageService;
    private final QuotaService quotaService;
    private final AdminSettingsService adminSettingsService;

    public AssetService(
            UploadedAssetRepository assetRepository,
            StorageService storageService,
            QuotaService quotaService,
            AdminSettingsService adminSettingsService
    ) {
        this.assetRepository = assetRepository;
        this.storageService = storageService;
        this.quotaService = quotaService;
        this.adminSettingsService = adminSettingsService;
    }

    @Transactional
    public UploadedAsset uploadImage(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "Please select an image file to upload.");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw ApiException.badRequest("FILE_TOO_LARGE", "Image size must not exceed 10 MB.");
        }
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        String ext = ALLOWED_IMAGE_EXT.get(contentType);
        if (ext == null) {
            throw ApiException.badRequest("UNSUPPORTED_FILE_TYPE", "Only JPG, PNG, and WebP images are supported.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("FILE_READ_FAILED", "Failed to read uploaded image.");
        }

        if (!matchesImageMagicBytes(bytes, contentType)) {
            throw ApiException.badRequest("INVALID_IMAGE_SIGNATURE", "File content does not match the declared image format.");
        }

        quotaService.checkStorageForUpload(userId, bytes.length);

        UUID assetId = UUID.randomUUID();
        String storagePath = userId + "/assets/" + assetId + "." + ext;
        storageService.uploadBytes(storagePath, bytes, contentType);

        int retentionDays = adminSettingsService.getInt("asset_retention_days", 14);

        UploadedAsset asset = new UploadedAsset();
        asset.setUserId(userId);
        asset.setOriginalFilename(sanitizeFilename(file.getOriginalFilename(), "image." + ext));
        asset.setStoragePath(storagePath);
        asset.setMimeType(contentType);
        asset.setFileSizeBytes(bytes.length);
        asset.setSha256Checksum(sha256Hex(bytes));
        asset.setRetentionExpiresAt(Instant.now().plus(retentionDays, ChronoUnit.DAYS));

        UploadedAsset saved = assetRepository.save(asset);
        quotaService.adjustStorageBytes(userId, null, bytes.length, Enums.UsageType.STORAGE_UPLOAD);
        return saved;
    }

    public UploadedAsset getOwnedAsset(UUID assetId, UUID userId) {
        return assetRepository.findByIdAndUserIdAndDeletedAtIsNull(assetId, userId)
                .orElseThrow(() -> ApiException.notFound("Uploaded asset not found or does not belong to you."));
    }

    public Page<UploadedAsset> listUserAssets(UUID userId, Pageable pageable) {
        return assetRepository.findByUserIdAndDeletedAtIsNull(userId, pageable);
    }

    public byte[] loadAssetBytes(UUID assetId, UUID userId) {
        UploadedAsset asset = getOwnedAsset(assetId, userId);
        return storageService.downloadBytes(asset.getStoragePath());
    }

    @Transactional
    public void deleteAsset(UUID assetId, UUID userId) {
        UploadedAsset asset = getOwnedAsset(assetId, userId);
        storageService.deleteObject(asset.getStoragePath());
        asset.setDeletedAt(Instant.now());
        assetRepository.save(asset);
        quotaService.adjustStorageBytes(userId, null, -asset.getFileSizeBytes(), Enums.UsageType.STORAGE_DELETE);
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void cleanupExpiredAssets() {
        List<UploadedAsset> expired = assetRepository.findByRetentionExpiresAtBeforeAndDeletedAtIsNull(Instant.now());
        for (UploadedAsset asset : expired) {
            try {
                storageService.deleteObject(asset.getStoragePath());
                asset.setDeletedAt(Instant.now());
                assetRepository.save(asset);
                quotaService.adjustStorageBytes(asset.getUserId(), null, -asset.getFileSizeBytes(), Enums.UsageType.STORAGE_DELETE);
            } catch (Exception ex) {
                log.warn("Failed to purge expired asset {}: {}", asset.getId(), ex.getMessage());
            }
        }
    }

    public ApiDtos.UploadedAssetDto toDto(UploadedAsset asset) {
        String previewUrl = "/api/assets/" + asset.getId() + "/content";
        return new ApiDtos.UploadedAssetDto(
                asset.getId().toString(),
                asset.getOriginalFilename(),
                asset.getMimeType(),
                asset.getFileSizeBytes(),
                previewUrl,
                asset.getRetentionExpiresAt(),
                asset.getCreatedAt()
        );
    }

    private boolean matchesImageMagicBytes(byte[] bytes, String mime) {
        if (bytes.length < 12) return false;
        return switch (mime) {
            case "image/jpeg" -> (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
            case "image/png" -> (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
            case "image/webp" -> bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
    }

    private String sanitizeFilename(String raw, String fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String clean = raw.replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.length() > 200 ? clean.substring(0, 200) : clean;
    }

    private String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (Exception ex) {
            return null;
        }
    }
}
