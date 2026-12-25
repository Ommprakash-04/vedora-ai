package ai.vidora.service;

import ai.vidora.config.VidoraProperties;
import ai.vidora.domain.Enums;
import ai.vidora.domain.GeneratedVideo;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.Project;
import ai.vidora.domain.UploadedAsset;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.provider.ProviderRegistry;
import ai.vidora.provider.VideoGenerationProvider;
import ai.vidora.repository.GeneratedVideoRepository;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.ProjectRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class GenerationService {

    private final GenerationJobRepository jobRepository;
    private final ProjectRepository projectRepository;
    private final GeneratedVideoRepository videoRepository;
    private final ProjectService projectService;
    private final AssetService assetService;
    private final QuotaService quotaService;
    private final ProviderRegistry providerRegistry;
    private final AdminSettingsService adminSettingsService;
    private final VidoraProperties properties;
    private final JobEventHub jobEventHub;

    public GenerationService(
            GenerationJobRepository jobRepository,
            ProjectRepository projectRepository,
            GeneratedVideoRepository videoRepository,
            ProjectService projectService,
            AssetService assetService,
            QuotaService quotaService,
            ProviderRegistry providerRegistry,
            AdminSettingsService adminSettingsService,
            VidoraProperties properties,
            JobEventHub jobEventHub
    ) {
        this.jobRepository = jobRepository;
        this.projectRepository = projectRepository;
        this.videoRepository = videoRepository;
        this.projectService = projectService;
        this.assetService = assetService;
        this.quotaService = quotaService;
        this.providerRegistry = providerRegistry;
        this.adminSettingsService = adminSettingsService;
        this.properties = properties;
        this.jobEventHub = jobEventHub;
    }

    @Transactional
    public ApiDtos.GenerationJobDto submitTextToVideo(UUID userId, ApiDtos.TextToVideoRequest req, String headerIdempotencyKey) {
        ensureNotInMaintenance();

        String idemKey = resolveIdempotencyKey(req.idempotencyKey(), headerIdempotencyKey);
        Optional<GenerationJob> existing = jobRepository.findByUserIdAndIdempotencyKey(userId, idemKey);
        if (existing.isPresent()) {
            return toDtoWithVideo(existing.get());
        }

        boolean demo = Boolean.TRUE.equals(req.demoMode());
        VideoGenerationProvider provider = providerRegistry.resolveForGeneration(req.providerId(), demo);
        String style = req.style() != null ? req.style() : "cinematic";
        String aspect = req.aspectRatio() != null ? req.aspectRatio() : "16:9";
        int duration = req.durationSeconds() != null ? req.durationSeconds() : 5;
        String quality = req.quality() != null ? req.quality() : "720p";

        providerRegistry.validateCapabilities(provider, false, style, aspect, duration, quality, null);
        quotaService.checkCanSubmitGeneration(userId, Enums.JobType.TEXT_TO_VIDEO);

        Project project = resolveOrCreateProject(userId, req.projectId(), req.projectTitle(), req.prompt(), Enums.ProjectType.TEXT_TO_VIDEO);

        GenerationJob job = new GenerationJob();
        job.setUserId(userId);
        job.setProjectId(project.getId());
        job.setJobType(Enums.JobType.TEXT_TO_VIDEO);
        job.setProviderId(provider.getProviderId());
        job.setDemoMode(provider.getCapabilities().demoOnly());
        job.setPrompt(req.prompt().trim());
        job.setStyle(style);
        job.setAspectRatio(aspect);
        job.setDurationSeconds(duration);
        job.setQuality(quality);
        job.setStatus(Enums.JobStatus.QUEUED);
        job.setProgressPercent(5);
        job.setStageMessage("Queued for " + provider.getDisplayName());
        job.setIdempotencyKey(idemKey);
        job.setMaxAttempts(properties.getQueue().getMaxAttempts());
        job.setTimeoutAt(Instant.now().plusSeconds(properties.getQueue().getJobTimeoutSeconds()));

        GenerationJob saved = jobRepository.save(job);
        project.setLatestStatus(Enums.ProjectStatus.QUEUED);
        projectRepository.save(project);

        quotaService.recordGenerationUsage(userId, saved.getId(), Enums.JobType.TEXT_TO_VIDEO);
        ApiDtos.GenerationJobDto dto = projectService.toJobDto(saved, null);
        jobEventHub.publish(dto);
        return dto;
    }

    @Transactional
    public ApiDtos.GenerationJobDto submitImageToVideo(UUID userId, ApiDtos.ImageToVideoRequest req, String headerIdempotencyKey) {
        ensureNotInMaintenance();

        String idemKey = resolveIdempotencyKey(req.idempotencyKey(), headerIdempotencyKey);
        Optional<GenerationJob> existing = jobRepository.findByUserIdAndIdempotencyKey(userId, idemKey);
        if (existing.isPresent()) {
            return toDtoWithVideo(existing.get());
        }

        UUID assetUuid;
        try {
            assetUuid = UUID.fromString(req.assetId());
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_ASSET_ID", "Invalid assetId format.");
        }
        UploadedAsset asset = assetService.getOwnedAsset(assetUuid, userId);

        boolean demo = Boolean.TRUE.equals(req.demoMode());
        VideoGenerationProvider provider = providerRegistry.resolveForGeneration(req.providerId(), demo);
        String motion = req.motionIntensity() != null ? req.motionIntensity() : "moderate";
        String aspect = req.aspectRatio() != null ? req.aspectRatio() : "16:9";
        int duration = req.durationSeconds() != null ? req.durationSeconds() : 5;
        String quality = req.quality() != null ? req.quality() : "720p";

        providerRegistry.validateCapabilities(provider, true, null, aspect, duration, quality, motion);
        quotaService.checkCanSubmitGeneration(userId, Enums.JobType.IMAGE_TO_VIDEO);

        Project project = resolveOrCreateProject(userId, req.projectId(), req.projectTitle(), req.prompt(), Enums.ProjectType.IMAGE_TO_VIDEO);

        GenerationJob job = new GenerationJob();
        job.setUserId(userId);
        job.setProjectId(project.getId());
        job.setSourceAssetId(asset.getId());
        job.setJobType(Enums.JobType.IMAGE_TO_VIDEO);
        job.setProviderId(provider.getProviderId());
        job.setDemoMode(provider.getCapabilities().demoOnly());
        job.setPrompt(req.prompt().trim());
        job.setMotionIntensity(motion);
        job.setAspectRatio(aspect);
        job.setDurationSeconds(duration);
        job.setQuality(quality);
        job.setStatus(Enums.JobStatus.QUEUED);
        job.setProgressPercent(5);
        job.setStageMessage("Queued for " + provider.getDisplayName());
        job.setIdempotencyKey(idemKey);
        job.setMaxAttempts(properties.getQueue().getMaxAttempts());
        job.setTimeoutAt(Instant.now().plusSeconds(properties.getQueue().getJobTimeoutSeconds()));

        GenerationJob saved = jobRepository.save(job);
        project.setLatestStatus(Enums.ProjectStatus.QUEUED);
        projectRepository.save(project);

        quotaService.recordGenerationUsage(userId, saved.getId(), Enums.JobType.IMAGE_TO_VIDEO);
        ApiDtos.GenerationJobDto dto = projectService.toJobDto(saved, null);
        jobEventHub.publish(dto);
        return dto;
    }

    public ApiDtos.GenerationJobDto getJob(UUID jobId, UUID userId) {
        GenerationJob job = jobRepository.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> ApiException.notFound("Generation job not found."));
        return toDtoWithVideo(job);
    }

    public Page<ApiDtos.GenerationJobDto> listUserJobs(UUID userId, Pageable pageable) {
        return jobRepository.findByUserId(userId, pageable).map(this::toDtoWithVideo);
    }

    @Transactional
    public ApiDtos.GenerationJobDto cancelJob(UUID jobId, UUID userId) {
        GenerationJob job = jobRepository.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> ApiException.notFound("Generation job not found."));
        if (job.getStatus() == Enums.JobStatus.COMPLETED
                || job.getStatus() == Enums.JobStatus.FAILED
                || job.getStatus() == Enums.JobStatus.CANCELLED) {
            throw ApiException.conflict("JOB_NOT_CANCELLABLE", "Job is already in terminal state: " + job.getStatus());
        }
        job.setStatus(Enums.JobStatus.CANCELLED);
        job.setStageMessage("Cancelled by user");
        job.setCompletedAt(Instant.now());
        GenerationJob saved = jobRepository.save(job);

        projectRepository.findById(job.getProjectId()).ifPresent(p -> {
            p.setLatestStatus(Enums.ProjectStatus.CANCELLED);
            projectRepository.save(p);
        });

        ApiDtos.GenerationJobDto dto = toDtoWithVideo(saved);
        jobEventHub.publish(dto);
        return dto;
    }

    @Transactional
    public ApiDtos.GenerationJobDto retryJob(UUID jobId, UUID userId) {
        GenerationJob job = jobRepository.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> ApiException.notFound("Generation job not found."));
        if (job.getStatus() != Enums.JobStatus.FAILED && job.getStatus() != Enums.JobStatus.CANCELLED) {
            throw ApiException.conflict("JOB_NOT_RETRYABLE", "Only FAILED or CANCELLED jobs can be retried.");
        }
        quotaService.checkCanSubmitGeneration(userId, job.getJobType());
        job.setStatus(Enums.JobStatus.QUEUED);
        job.setProgressPercent(5);
        job.setErrorCode(null);
        job.setErrorMessage(null);
        job.setAttemptCount(0);
        job.setNextRetryAt(null);
        job.setLockedBy(null);
        job.setLockedAt(null);
        job.setCompletedAt(null);
        job.setTimeoutAt(Instant.now().plusSeconds(properties.getQueue().getJobTimeoutSeconds()));
        job.setStageMessage("Re-queued for retry");
        GenerationJob saved = jobRepository.save(job);

        projectRepository.findById(job.getProjectId()).ifPresent(p -> {
            p.setLatestStatus(Enums.ProjectStatus.QUEUED);
            projectRepository.save(p);
        });

        ApiDtos.GenerationJobDto dto = toDtoWithVideo(saved);
        jobEventHub.publish(dto);
        return dto;
    }

    public ApiDtos.GenerationJobDto toDtoWithVideo(GenerationJob job) {
        GeneratedVideo video = videoRepository.findByJobId(job.getId()).orElse(null);
        return projectService.toJobDto(job, video);
    }

    private Project resolveOrCreateProject(UUID userId, String projectIdRaw, String titleRaw, String prompt, Enums.ProjectType type) {
        if (projectIdRaw != null && !projectIdRaw.isBlank()) {
            UUID pid = UUID.fromString(projectIdRaw);
            return projectService.getOwnedProject(pid, userId);
        }
        String derivedTitle = (titleRaw != null && !titleRaw.isBlank())
                ? titleRaw.trim()
                : prompt.trim().substring(0, Math.min(48, prompt.trim().length()));
        Project p = new Project();
        p.setUserId(userId);
        p.setTitle(derivedTitle);
        p.setProjectType(type);
        p.setLatestStatus(Enums.ProjectStatus.QUEUED);
        return projectRepository.save(p);
    }

    private void ensureNotInMaintenance() {
        if (adminSettingsService.getBoolean("maintenance_mode", false)) {
            throw ApiException.serviceUnavailable("MAINTENANCE_MODE", "Video generation is temporarily paused for maintenance.");
        }
    }

    private String resolveIdempotencyKey(String bodyKey, String headerKey) {
        String key = (headerKey != null && !headerKey.isBlank()) ? headerKey : bodyKey;
        if (key != null && !key.isBlank()) {
            return key.trim();
        }
        return UUID.randomUUID().toString();
    }
}
