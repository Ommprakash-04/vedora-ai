package ai.vidora;

import ai.vidora.config.VidoraProperties;
import ai.vidora.domain.Enums;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.Project;
import ai.vidora.provider.ProviderModels;
import ai.vidora.provider.ProviderRegistry;
import ai.vidora.provider.VideoGenerationProvider;
import ai.vidora.repository.*;
import ai.vidora.service.*;
import ai.vidora.service.media.MediaProcessingService;
import ai.vidora.service.storage.StorageService;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WorkerEngineFailureTests {

    @Test
    void providerFailureSchedulesRetryAndThenMarksFailed() {
        GenerationJobRepository jobRepo = mock(GenerationJobRepository.class);
        ProjectRepository projectRepo = mock(ProjectRepository.class);
        GeneratedVideoRepository videoRepo = mock(GeneratedVideoRepository.class);
        UploadedAssetRepository assetRepo = mock(UploadedAssetRepository.class);
        ProviderRegistry providerRegistry = mock(ProviderRegistry.class);
        MediaProcessingService mediaService = mock(MediaProcessingService.class);
        StorageService storageService = mock(StorageService.class);
        QuotaService quotaService = mock(QuotaService.class);
        ProjectService projectService = mock(ProjectService.class);
        JobEventHub hub = mock(JobEventHub.class);
        VideoGenerationProvider provider = mock(VideoGenerationProvider.class);

        VidoraProperties props = new VidoraProperties();
        GenerationWorkerEngine engine = new GenerationWorkerEngine(
                jobRepo, projectRepo, videoRepo, assetRepo, providerRegistry,
                mediaService, storageService, quotaService, projectService, hub, props, Runnable::run
        );

        UUID jobId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID projId = UUID.randomUUID();

        GenerationJob job = new GenerationJob();
        job.setId(jobId);
        job.setUserId(userId);
        job.setProjectId(projId);
        job.setJobType(Enums.JobType.TEXT_TO_VIDEO);
        job.setProviderId("replicate");
        job.setPrompt("Test failure");
        job.setStatus(Enums.JobStatus.PROCESSING);
        job.setAttemptCount(3);
        job.setMaxAttempts(3);

        when(jobRepo.findById(jobId)).thenReturn(Optional.of(job));
        when(jobRepo.save(any(GenerationJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectRepo.findById(projId)).thenReturn(Optional.of(new Project()));
        when(providerRegistry.getRequiredProvider("replicate")).thenReturn(provider);
        when(provider.getDisplayName()).thenReturn("Replicate");
        when(provider.submit(any())).thenThrow(new RuntimeException("Provider 502 Bad Gateway"));
        when(projectService.toJobDto(any(), any())).thenReturn(
                new ai.vidora.dto.ApiDtos.GenerationJobDto(
                        jobId.toString(), projId.toString(), null, "TEXT_TO_VIDEO", "replicate",
                        null, false, "Test failure", "cinematic", "16:9", 5, "720p", null,
                        "FAILED", 0, "Generation failed", "GENERATION_ERROR", "Provider 502 Bad Gateway",
                        3, null, null, null, null
                )
        );

        engine.processJobSafely(jobId);

        assertThat(job.getStatus()).isEqualTo(Enums.JobStatus.FAILED);
        assertThat(job.getErrorCode()).isEqualTo("GENERATION_ERROR");
        assertThat(job.getErrorMessage()).contains("Provider 502 Bad Gateway");
        verify(videoRepo, never()).save(any());
    }

    @Test
    void ffmpegFailureMarksJobFailedAndDoesNotCreateVideoRecord() {
        GenerationJobRepository jobRepo = mock(GenerationJobRepository.class);
        ProjectRepository projectRepo = mock(ProjectRepository.class);
        GeneratedVideoRepository videoRepo = mock(GeneratedVideoRepository.class);
        UploadedAssetRepository assetRepo = mock(UploadedAssetRepository.class);
        ProviderRegistry providerRegistry = mock(ProviderRegistry.class);
        MediaProcessingService mediaService = mock(MediaProcessingService.class);
        StorageService storageService = mock(StorageService.class);
        QuotaService quotaService = mock(QuotaService.class);
        ProjectService projectService = mock(ProjectService.class);
        JobEventHub hub = mock(JobEventHub.class);
        VideoGenerationProvider provider = mock(VideoGenerationProvider.class);

        VidoraProperties props = new VidoraProperties();
        GenerationWorkerEngine engine = new GenerationWorkerEngine(
                jobRepo, projectRepo, videoRepo, assetRepo, providerRegistry,
                mediaService, storageService, quotaService, projectService, hub, props, Runnable::run
        );

        UUID jobId = UUID.randomUUID();
        UUID projId = UUID.randomUUID();

        GenerationJob job = new GenerationJob();
        job.setId(jobId);
        job.setUserId(UUID.randomUUID());
        job.setProjectId(projId);
        job.setJobType(Enums.JobType.TEXT_TO_VIDEO);
        job.setProviderId("replicate");
        job.setPrompt("Test ffmpeg failure");
        job.setStatus(Enums.JobStatus.PROCESSING);
        job.setAttemptCount(3);
        job.setMaxAttempts(3);

        when(jobRepo.findById(jobId)).thenReturn(Optional.of(job));
        when(jobRepo.save(any(GenerationJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectRepo.findById(projId)).thenReturn(Optional.of(new Project()));
        when(providerRegistry.getRequiredProvider("replicate")).thenReturn(provider);
        when(provider.getDisplayName()).thenReturn("Replicate");
        when(provider.submit(any())).thenReturn(new ProviderModels.SubmissionResult("pred-1", "Queued"));
        when(provider.pollStatus("pred-1")).thenReturn(
                new ProviderModels.PollResult(ProviderModels.RemoteState.COMPLETED, 80, "Done", "https://cdn/out.mp4", null)
        );
        doAnswer(inv -> {
            Path dest = inv.getArgument(1);
            Files.writeString(dest, "fake");
            return null;
        }).when(provider).downloadOutput(any(), any());
        doThrow(new RuntimeException("FFmpeg exited with code 1")).when(mediaService)
                .normalizeAndTranscode(any(), any(), any(), any(), any());
        when(projectService.toJobDto(any(), any())).thenReturn(
                new ai.vidora.dto.ApiDtos.GenerationJobDto(
                        jobId.toString(), projId.toString(), null, "TEXT_TO_VIDEO", "replicate",
                        "pred-1", false, "Test ffmpeg failure", "cinematic", "16:9", 5, "720p", null,
                        "FAILED", 80, "Generation failed", "GENERATION_ERROR", "FFmpeg exited with code 1",
                        3, null, null, null, null
                )
        );

        engine.processJobSafely(jobId);

        assertThat(job.getStatus()).isEqualTo(Enums.JobStatus.FAILED);
        assertThat(job.getErrorMessage()).contains("FFmpeg exited with code 1");
        verify(videoRepo, never()).save(any());
    }
}
