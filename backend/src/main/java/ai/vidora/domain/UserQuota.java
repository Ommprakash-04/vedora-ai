package ai.vidora.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "user_quotas")
public class UserQuota {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "daily_t2v_limit", nullable = false)
    private int dailyT2vLimit = 5;

    @Column(name = "daily_i2v_limit", nullable = false)
    private int dailyI2vLimit = 5;

    @Column(name = "max_concurrent_jobs", nullable = false)
    private int maxConcurrentJobs = 2;

    @Column(name = "max_storage_bytes", nullable = false)
    private long maxStorageBytes = 524_288_000L;

    @Column(name = "used_storage_bytes", nullable = false)
    private long usedStorageBytes = 0L;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    @PreUpdate
    public void onSave() {
        updatedAt = Instant.now();
    }
}
