package ai.vidora.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "generated_videos")
public class GeneratedVideo {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "job_id", nullable = false, unique = true)
    private UUID jobId;

    @Column(name = "storage_bucket", nullable = false, length = 100)
    private String storageBucket = "vidora-assets";

    @Column(name = "storage_path", nullable = false, unique = true)
    private String storagePath;

    @Column(name = "thumbnail_storage_path")
    private String thumbnailStoragePath;

    @Column(name = "mime_type", nullable = false, length = 80)
    private String mimeType = "video/mp4";

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "duration_seconds", nullable = false)
    private double durationSeconds;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "aspect_ratio", nullable = false, length = 10)
    private String aspectRatio;

    @Column(name = "has_audio", nullable = false)
    private boolean hasAudio = false;

    @Column(name = "is_demo_output", nullable = false)
    private boolean demoOutput = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @PrePersist
    public void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
