package ai.vidora.service;

import ai.vidora.config.VidoraProperties;
import ai.vidora.domain.Enums;
import ai.vidora.domain.GeneratedVideo;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.UploadedAsset;
import ai.vidora.exception.ApiException;
import ai.vidora.provider.ProviderModels;
import ai.vidora.provider.ProviderRegistry;
import ai.vidora.provider.VideoGenerationProvider;
import ai.vidora.repository.GeneratedVideoRepository;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.ProjectRepository;
import ai.vidora.repository.UploadedAssetRepository;
import ai.vidora.service.media.MediaProcessingService;
import ai.vidora.service.storage.StorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * Durable database-backed asynchronous video generation worker.
 * Claims queued jobs atomically, executes AI provider submission + polling,
 * orchestrates FFmpeg normalization & thumbnail extraction, uploads to private storage,
 * and pushes real-time SSE updates.
 */
@Slf4j
@Component
public class GenerationWorkerEngine {

    private final GenerationJobRepository jobRepository;
    private final ProjectRepository projectRepository;
    private final GeneratedVideoRepository videoRepository;
    private final UploadedAssetRepository assetRepository;
    private final ProviderRegistry providerRegistry;
    private final MediaProcessingService mediaProcessingService;
    private final StorageService storageService;
    private final QuotaService quotaService;
    private final ProjectService projectService;
    private final JobEventHub jobEventHub;
    private final VidoraProperties properties;
    private final Executor executor;

    public GenerationWorkerEngine(
            GenerationJobRepository jobRepository,
            ProjectRepository projectRepository,
            GeneratedVideoRepository videoRepository,
            UploadedAssetRepository assetRepository,
            ProviderRegistry providerRegistry,
            MediaProcessingService mediaProcessingService,
            StorageService storageService,
            QuotaService quotaService,
            ProjectService projectService,
            JobEventHub jobEventHub,
            VidoraProperties properties,
            @Qualifier("generationExecutor") Executor executor
    ) {
        this.jobRepository = jobRepository;
        this.projectRepository = projectRepository;
        this.videoRepository = videoRepository;
        this.assetRepository = assetRepository;
        this.providerRegistry = providerRegistry;
        this.mediaProcessingService = mediaProcessingService;
        this.storageService = storageService;
        this.quotaService = quotaService;
        this.projectService = projectService;
        this.jobEventHub = jobEventHub;
        this.properties = properties;
        this.executor = executor;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverOrphanedJobsOnStartup() {
        Instant staleCutoff = Instant.now().minusSeconds(60);
        List<GenerationJob> orphaned = jobRepository.findOrphanedLockedJobs(staleCutoff);
        for (GenerationJob job : orphaned) {
            log.warn("Recovering orphaned job {} back to QUEUED", job.getId());
            job.setStatus(Enums.JobStatus.QUEUED);
            job.setLockedBy(null);
            job.setLockedAt(null);
            job.setStageMessage("Recovered after worker restart; re-queued");
            jobRepository.save(job);
        }
    }

    @Scheduled(fixedDelayString = "${vidora.queue.poll-interval-ms:1500}")
    public void pollAndDispatchJobs() {
        handleTimeouts();

        List<GenerationJob> ready = jobRepository.findReadyQueuedJobs(Instant.now(), PageRequest.of(0, 4));
        for (GenerationJob candidate : ready) {
            int claimed = claimAtomically(candidate.getId());
            if (claimed > 0) {
                executor.execute(() -> processJobSafely(candidate.getId()));
            }
        }
    }

    @Transactional
    protected int claimAtomically(UUID jobId) {
        return jobRepository.claimQueuedJob(jobId, properties.getQueue().getWorkerId(), Instant.now());
    }

    @Transactional
    protected void handleTimeouts() {
        List<GenerationJob> timedOut = jobRepository.findTimedOutJobs(Instant.now());
        for (GenerationJob job : timedOut) {
            log.warn("Generation job {} timed out", job.getId());
            markFailed(job, "JOB_TIMEOUT", "Video generation exceeded maximum allowed processing time.", false);
        }
    }

    public void processJobSafely(UUID jobId) {
        Path workDir = null;
        try {
            GenerationJob job = jobRepository.findById(jobId).orElse(null);
            if (job == null || job.getStatus() == Enums.JobStatus.CANCELLED) {
                return;
            }

            workDir = Files.createTempDirectory("vidora-job-" + jobId + "-");
            VideoGenerationProvider provider = providerRegistry.getRequiredProvider(job.getProviderId());

            updateProgress(job, Enums.JobStatus.PROCESSING, 15, "Submitting request to " + provider.getDisplayName() + "...", Enums.ProjectStatus.PROCESSING);

            String signedSourceUrl = null;
            byte[] sourceBytes = null;
            String sourceMime = null;
            if (job.getSourceAssetId() != null) {
                UploadedAsset asset = assetRepository.findById(job.getSourceAssetId())
                        .orElseThrow(() -> new IllegalStateException("Source asset no longer exists."));
                sourceMime = asset.getMimeType();
                signedSourceUrl = storageService.createSignedDownloadUrl(asset.getStoragePath(), 900);
                if (signedSourceUrl == null || job.isDemoMode()) {
                    sourceBytes = storageService.downloadBytes(asset.getStoragePath());
                }
            }

            ProviderModels.GenerationCommand command = new ProviderModels.GenerationCommand(
                    job.getId().toString(),
                    job.getJobType() == Enums.JobType.IMAGE_TO_VIDEO,
                    job.getPrompt(),
                    job.getStyle(),
                    job.getAspectRatio(),
                    job.getDurationSeconds(),
                    job.getQuality(),
                    job.getMotionIntensity(),
                    signedSourceUrl,
                    sourceBytes,
                    sourceMime
            );

            ProviderModels.SubmissionResult submission = provider.submit(command);
            job.setProviderJobId(submission.providerJobId());
            updateProgress(job, Enums.JobStatus.PROCESSING, 25, submission.initialStageMessage(), Enums.ProjectStatus.PROCESSING);

            ProviderModels.PollResult pollResult = pollUntilTerminal(job, provider);
            if (pollResult.state() == ProviderModels.RemoteState.FAILED) {
                throw new IllegalStateException(pollResult.errorMessage() != null ? pollResult.errorMessage() : "Provider generation failed");
            }
            if (isCancelled(jobId)) {
                return;
            }

            updateProgress(job, Enums.JobStatus.RENDERING, 80, "Downloading AI output & starting FFmpeg post-processing...", Enums.ProjectStatus.RENDERING);

            Path rawFile = workDir.resolve("raw.mp4");
            Path finalMp4 = workDir.resolve("final.mp4");
            Path thumbJpg = workDir.resolve("thumb.jpg");

            provider.downloadOutput(pollResult.outputVideoUrl(), rawFile);
            mediaProcessingService.normalizeAndTranscode(rawFile, finalMp4, job.getAspectRatio(), job.getQuality(), null);

            updateProgress(job, Enums.JobStatus.RENDERING, 90, "Validating video stream & extracting thumbnail...", Enums.ProjectStatus.RENDERING);
            MediaProcessingService.VideoMetadata meta = mediaProcessingService.probeMetadata(finalMp4);
            mediaProcessingService.extractThumbnail(finalMp4, thumbJpg);

            UUID videoId = UUID.randomUUID();
            String videoStoragePath = job.getUserId() + "/videos/" + videoId + ".mp4";
            String thumbStoragePath = job.getUserId() + "/thumbnails/" + videoId + ".jpg";

            storageService.uploadFile(videoStoragePath, finalMp4, "video/mp4");
            storageService.uploadFile(thumbStoragePath, thumbJpg, "image/jpeg");

            GeneratedVideo video = new GeneratedVideo();
            video.setUserId(job.getUserId());
            video.setProjectId(job.getProjectId());
            video.setJobId(job.getId());
            video.setStoragePath(videoStoragePath);
            video.setThumbnailStoragePath(thumbStoragePath);
            video.setFileSizeBytes(meta.fileSizeBytes());
            video.setDurationSeconds(meta.durationSeconds());
            video.setWidth(meta.width());
            video.setHeight(meta.height());
            video.setAspectRatio(job.getAspectRatio());
            video.setHasAudio(meta.hasAudio());
            video.setDemoOutput(job.isDemoMode());
            GeneratedVideo savedVideo = videoRepository.save(video);

            quotaService.adjustStorageBytes(job.getUserId(), job.getId(), meta.fileSizeBytes(), Enums.UsageType.FFMPEG_PROCESS);

            job.setStatus(Enums.JobStatus.COMPLETED);
            job.setProgressPercent(100);
            job.setStageMessage(job.isDemoMode() ? "Demo sample ready (Not real AI)" : "Video generation completed");
            job.setCompletedAt(Instant.now());
            job.setLockedBy(null);
            job.setLockedAt(null);
            GenerationJob doneJob = jobRepository.save(job);

            projectRepository.findById(job.getProjectId()).ifPresent(p -> {
                p.setLatestStatus(Enums.ProjectStatus.COMPLETED);
                p.setThumbnailStoragePath(thumbStoragePath);
                projectRepository.save(p);
            });

            jobEventHub.publish(projectService.toJobDto(doneJob, savedVideo));
        } catch (Exception ex) {
            log.error("Error processing generation job {}: {}", jobId, ex.getMessage(), ex);
            jobRepository.findById(jobId).ifPresent(job -> {
                if (job.getStatus() != Enums.JobStatus.CANCELLED) {
                    boolean nonRetryableClientError = ex instanceof ApiException apiEx && apiEx.getStatus().is4xxClientError();
                    boolean canRetry = !nonRetryableClientError && job.getAttemptCount() < job.getMaxAttempts();
                    String code = ex instanceof ApiException apiEx ? apiEx.getCode() : "GENERATION_ERROR";
                    markFailed(job, code, ex.getMessage(), canRetry);
                }
            });
        } finally {
            cleanupTempDir(workDir);
        }
    }

    private ProviderModels.PollResult pollUntilTerminal(GenerationJob job, VideoGenerationProvider provider) throws InterruptedException {
        int maxPolls = 180;
        for (int i = 0; i < maxPolls; i++) {
            if (isCancelled(job.getId())) {
                return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Cancelled", null, "Job cancelled");
            }
            ProviderModels.PollResult result = provider.pollStatus(job.getProviderJobId());
            if (result.state() == ProviderModels.RemoteState.COMPLETED || result.state() == ProviderModels.RemoteState.FAILED) {
                return result;
            }
            int progress = Math.max(job.getProgressPercent(), Math.min(75, result.progressPercent()));
            updateProgress(job, Enums.JobStatus.PROCESSING, progress, result.stageMessage(), Enums.ProjectStatus.PROCESSING);
            Thread.sleep(job.isDemoMode() ? 350L : 2500L);
        }
        return new ProviderModels.PollResult(ProviderModels.RemoteState.FAILED, 0, "Timed out waiting for provider", null, "Provider polling limit exceeded");
    }

    private boolean isCancelled(UUID jobId) {
        return jobRepository.findById(jobId).map(j -> j.getStatus() == Enums.JobStatus.CANCELLED).orElse(true);
    }

    private void updateProgress(GenerationJob job, Enums.JobStatus status, int progress, String message, Enums.ProjectStatus projectStatus) {
        job.setStatus(status);
        job.setProgressPercent(progress);
        job.setStageMessage(message);
        job.setLockedAt(Instant.now());
        GenerationJob saved = jobRepository.save(job);
        projectRepository.findById(job.getProjectId()).ifPresent(p -> {
            p.setLatestStatus(projectStatus);
            projectRepository.save(p);
        });
        jobEventHub.publish(projectService.toJobDto(saved, null));
    }

    private void markFailed(GenerationJob job, String code, String message, boolean scheduleRetry) {
        if (scheduleRetry) {
            long backoffSeconds = (long) Math.pow(2, Math.max(1, job.getAttemptCount())) * 5L;
            job.setStatus(Enums.JobStatus.QUEUED);
            job.setNextRetryAt(Instant.now().plusSeconds(backoffSeconds));
            job.setLockedBy(null);
            job.setLockedAt(null);
            job.setErrorCode(code);
            job.setErrorMessage(message);
            job.setStageMessage("Retrying in " + backoffSeconds + "s (attempt " + job.getAttemptCount() + "/" + job.getMaxAttempts() + ")");
            GenerationJob saved = jobRepository.save(job);
            jobEventHub.publish(projectService.toJobDto(saved, null));
            return;
        }

        job.setStatus(Enums.JobStatus.FAILED);
        job.setErrorCode(code);
        job.setErrorMessage(message);
        job.setStageMessage("Generation failed");
        job.setCompletedAt(Instant.now());
        job.setLockedBy(null);
        job.setLockedAt(null);
        GenerationJob saved = jobRepository.save(job);
        projectRepository.findById(job.getProjectId()).ifPresent(p -> {
            p.setLatestStatus(Enums.ProjectStatus.FAILED);
            projectRepository.save(p);
        });
        jobEventHub.publish(projectService.toJobDto(saved, null));
    }

    private void cleanupTempDir(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        } catch (IOException ignored) {}
    }
}
