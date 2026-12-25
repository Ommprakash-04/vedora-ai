package ai.vidora.repository;

import ai.vidora.domain.GeneratedVideo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GeneratedVideoRepository extends JpaRepository<GeneratedVideo, UUID> {
    Optional<GeneratedVideo> findByIdAndUserId(UUID id, UUID userId);
    Optional<GeneratedVideo> findByJobId(UUID jobId);
    List<GeneratedVideo> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    Page<GeneratedVideo> findByUserId(UUID userId, Pageable pageable);
    long countByUserId(UUID userId);
}
