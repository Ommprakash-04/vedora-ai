package ai.vidora.repository;

import ai.vidora.domain.Enums;
import ai.vidora.domain.GenerationJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GenerationJobRepository extends JpaRepository<GenerationJob, UUID> {

    Optional<GenerationJob> findByIdAndUserId(UUID id, UUID userId);

    Optional<GenerationJob> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    Page<GenerationJob> findByUserId(UUID userId, Pageable pageable);

    List<GenerationJob> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    long countByUserIdAndStatusIn(UUID userId, Collection<Enums.JobStatus> statuses);

    long countByStatus(Enums.JobStatus status);

    @Query("""
            SELECT j FROM GenerationJob j
            WHERE j.status = 'QUEUED'
              AND (j.nextRetryAt IS NULL OR j.nextRetryAt <= :now)
            ORDER BY j.createdAt ASC
            """)
    List<GenerationJob> findReadyQueuedJobs(@Param("now") Instant now, Pageable pageable);

    @Transactional
    @Modifying
    @Query("""
            UPDATE GenerationJob j
            SET j.status = 'PROCESSING',
                j.lockedBy = :workerId,
                j.lockedAt = :now,
                j.startedAt = COALESCE(j.startedAt, :now),
                j.attemptCount = j.attemptCount + 1,
                j.updatedAt = :now
            WHERE j.id = :jobId AND j.status = 'QUEUED'
            """)
    int claimQueuedJob(@Param("jobId") UUID jobId, @Param("workerId") String workerId, @Param("now") Instant now);

    @Query("""
            SELECT j FROM GenerationJob j
            WHERE j.status IN ('PROCESSING', 'RENDERING')
              AND j.timeoutAt IS NOT NULL
              AND j.timeoutAt < :now
            """)
    List<GenerationJob> findTimedOutJobs(@Param("now") Instant now);

    @Query("""
            SELECT j FROM GenerationJob j
            WHERE j.status IN ('PROCESSING', 'RENDERING')
              AND j.lockedAt IS NOT NULL
              AND j.lockedAt < :staleCutoff
            """)
    List<GenerationJob> findOrphanedLockedJobs(@Param("staleCutoff") Instant staleCutoff);
}
