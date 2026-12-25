package ai.vidora.dto;

import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record ApiResponse<T>(boolean success, T data, String message, Instant timestamp) {
        public static <T> ApiResponse<T> ok(T data) {
            return new ApiResponse<>(true, data, null, Instant.now());
        }

        public static <T> ApiResponse<T> ok(T data, String message) {
            return new ApiResponse<>(true, data, message, Instant.now());
        }
    }

    public record PageResponse<T>(
            List<T> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
        public static <T> PageResponse<T> from(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }

    public record ProfileDto(
            String id,
            String email,
            String fullName,
            String avatarUrl,
            String role,
            String status,
            boolean emailVerified,
            Instant lastActiveAt,
            Instant createdAt
    ) {}

    public record UpdateProfileRequest(
            @jakarta.validation.constraints.Size(min = 1, max = 120, message = "Full name must be between 1 and 120 characters")
            String fullName,
            @jakarta.validation.constraints.Size(max = 500)
            String avatarUrl
    ) {}

    public record QuotaSummaryDto(
            int dailyT2vLimit,
            long dailyT2vUsed,
            int dailyI2vLimit,
            long dailyI2vUsed,
            int maxConcurrentJobs,
            long activeConcurrentJobs,
            long maxStorageBytes,
            long usedStorageBytes
    ) {}

    public record ProjectDto(
            String id,
            String title,
            String description,
            String projectType,
            String latestStatus,
            String thumbnailUrl,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CreateProjectRequest(
            @jakarta.validation.constraints.NotBlank(message = "Project title is required")
            @jakarta.validation.constraints.Size(min = 2, max = 160, message = "Title must be 2 to 160 characters")
            String title,
            @jakarta.validation.constraints.Size(max = 1000)
            String description,
            String projectType
    ) {}

    public record UpdateProjectRequest(
            @jakarta.validation.constraints.NotBlank(message = "Project title is required")
            @jakarta.validation.constraints.Size(min = 2, max = 160, message = "Title must be 2 to 160 characters")
            String title,
            @jakarta.validation.constraints.Size(max = 1000)
            String description
    ) {}

    public record UploadedAssetDto(
            String id,
            String originalFilename,
            String mimeType,
            long fileSizeBytes,
            String previewUrl,
            Instant retentionExpiresAt,
            Instant createdAt
    ) {}

    public record TextToVideoRequest(
            String projectId,
            @jakarta.validation.constraints.Size(max = 160)
            String projectTitle,
            @jakarta.validation.constraints.NotBlank(message = "Prompt is required")
            @jakarta.validation.constraints.Size(min = 5, max = 2000, message = "Prompt must be between 5 and 2000 characters")
            String prompt,
            @jakarta.validation.constraints.Pattern(regexp = "^(cinematic|realistic|anime|cartoon)$", message = "Unsupported video style")
            String style,
            @jakarta.validation.constraints.Pattern(regexp = "^(16:9|9:16|1:1)$", message = "Aspect ratio must be 16:9, 9:16, or 1:1")
            String aspectRatio,
            @jakarta.validation.constraints.Min(2) @jakarta.validation.constraints.Max(30)
            Integer durationSeconds,
            @jakarta.validation.constraints.Pattern(regexp = "^(480p|720p|1080p)$", message = "Quality must be 480p, 720p, or 1080p")
            String quality,
            String providerId,
            Boolean demoMode,
            String idempotencyKey
    ) {}

    public record ImageToVideoRequest(
            String projectId,
            @jakarta.validation.constraints.Size(max = 160)
            String projectTitle,
            @jakarta.validation.constraints.NotBlank(message = "Source image assetId is required")
            String assetId,
            @jakarta.validation.constraints.NotBlank(message = "Animation prompt is required")
            @jakarta.validation.constraints.Size(min = 3, max = 2000, message = "Animation prompt must be between 3 and 2000 characters")
            String prompt,
            @jakarta.validation.constraints.Pattern(regexp = "^(subtle|moderate|dynamic)$", message = "Motion must be subtle, moderate, or dynamic")
            String motionIntensity,
            @jakarta.validation.constraints.Pattern(regexp = "^(16:9|9:16|1:1)$", message = "Aspect ratio must be 16:9, 9:16, or 1:1")
            String aspectRatio,
            @jakarta.validation.constraints.Min(2) @jakarta.validation.constraints.Max(30)
            Integer durationSeconds,
            @jakarta.validation.constraints.Pattern(regexp = "^(480p|720p|1080p)$", message = "Quality must be 480p, 720p, or 1080p")
            String quality,
            String providerId,
            Boolean demoMode,
            String idempotencyKey
    ) {}

    public record GenerationJobDto(
            String id,
            String projectId,
            String sourceAssetId,
            String jobType,
            String providerId,
            String providerJobId,
            boolean demoMode,
            String prompt,
            String style,
            String aspectRatio,
            int durationSeconds,
            String quality,
            String motionIntensity,
            String status,
            int progressPercent,
            String stageMessage,
            String errorCode,
            String errorMessage,
            int attemptCount,
            GeneratedVideoDto video,
            Instant createdAt,
            Instant updatedAt,
            Instant completedAt
    ) {}

    public record GeneratedVideoDto(
            String id,
            String projectId,
            String jobId,
            String mimeType,
            long fileSizeBytes,
            double durationSeconds,
            int width,
            int height,
            String aspectRatio,
            boolean hasAudio,
            boolean demoOutput,
            String streamUrl,
            String thumbnailUrl,
            Instant createdAt
    ) {}

    public record ProjectDetailDto(
            ProjectDto project,
            List<GenerationJobDto> jobs,
            List<GeneratedVideoDto> videos
    ) {}

    public record ProviderCapabilitiesDto(
            String id,
            String displayName,
            boolean configured,
            boolean healthy,
            boolean demoOnly,
            boolean supportsTextToVideo,
            boolean supportsImageToVideo,
            List<String> supportedStyles,
            List<String> supportedAspectRatios,
            List<Integer> supportedDurations,
            List<String> supportedQualities,
            List<String> supportedMotions,
            String statusMessage
    ) {}

    public record ProvidersOverviewDto(
            boolean externalProviderConfigured,
            boolean demoModeAvailable,
            String activeProviderId,
            String configurationGuidance,
            List<ProviderCapabilitiesDto> providers
    ) {}

    public record ContactSubmissionRequest(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 2, max = 100)
            String name,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email
            String email,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 3, max = 140)
            String subject,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 10, max = 3000)
            String message
    ) {}

    public record AdminAnalyticsDto(
            long totalUsers,
            long activeUsersLast7Days,
            long totalProjects,
            long totalJobs,
            long completedJobs,
            long failedJobs,
            long activeQueuedOrProcessingJobs,
            long totalStorageBytesUsed,
            boolean ffmpegHealthy,
            List<ProviderCapabilitiesDto> providerHealth
    ) {}

    public record AdminUpdateUserRequest(
            @jakarta.validation.constraints.Pattern(regexp = "^(USER|ADMIN)$")
            String role,
            @jakarta.validation.constraints.Pattern(regexp = "^(ACTIVE|SUSPENDED)$")
            String status
    ) {}

    public record AdminUpdateQuotaRequest(
            @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(10000)
            Integer dailyT2vLimit,
            @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(10000)
            Integer dailyI2vLimit,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(20)
            Integer maxConcurrentJobs,
            @jakarta.validation.constraints.Min(0)
            Long maxStorageBytes
    ) {}

    public record AdminSettingUpdateRequest(
            @jakarta.validation.constraints.NotBlank
            String settingValue
    ) {}
}
