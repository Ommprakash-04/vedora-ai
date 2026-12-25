package ai.vidora.repository;

import ai.vidora.domain.UploadedAsset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UploadedAssetRepository extends JpaRepository<UploadedAsset, UUID> {
    Optional<UploadedAsset> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
    Page<UploadedAsset> findByUserIdAndDeletedAtIsNull(UUID userId, Pageable pageable);
    List<UploadedAsset> findByRetentionExpiresAtBeforeAndDeletedAtIsNull(Instant now);
}
