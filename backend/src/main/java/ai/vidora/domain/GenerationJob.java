package ai.vidora.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "generation_jobs", uniqueConstraints = {
        @UniqueConstraint(name = "uq_generation_jobs_user_idempotency", columnNames = {"user_id", "idempotency_key"})
})
public class GenerationJob {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "source_asset_id")
    private UUID sourceAssetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 30)
    private Enums.JobType jobType;

    @Column(name = "provider_id", nullable = false, length = 50)
    private String providerId;

    @Column(name = "provider_job_id", length = 200)
    private String providerJobId;

    @Column(name = "is_demo_mode", nullable = false)
    private boolean demoMode = false;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(length = 40)
    private String style;

    @Column(name = "aspect_ratio", nullable = false, length = 10)
    private String aspectRatio = "16:9";

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds = 5;

    @Column(nullable = false, length = 20)
    private String quality = "720p";

    @Column(name = "motion_intensity", length = 20)
    private String motionIntensity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Enums.JobStatus status = Enums.JobStatus.QUEUED;

    @Column(name = "progress_percent", nullable = false)
    private int progressPercent = 0;

    @Column(name = "stage_message")
    private String stageMessage;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 3;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "locked_by", length = 100)
    private String lockedBy;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "timeout_at")
    private Instant timeoutAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    public void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = Instant.now();
    }
}
