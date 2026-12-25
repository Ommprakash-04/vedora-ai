package ai.vidora.service;

import ai.vidora.domain.Enums;
import ai.vidora.domain.GeneratedVideo;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.Project;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.repository.GeneratedVideoRepository;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.ProjectRepository;
import ai.vidora.service.storage.StorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final GenerationJobRepository jobRepository;
    private final GeneratedVideoRepository videoRepository;
    private final StorageService storageService;
    private final QuotaService quotaService;

    public ProjectService(
            ProjectRepository projectRepository,
            GenerationJobRepository jobRepository,
            GeneratedVideoRepository videoRepository,
            StorageService storageService,
            QuotaService quotaService
    ) {
        this.projectRepository = projectRepository;
        this.jobRepository = jobRepository;
        this.videoRepository = videoRepository;
        this.storageService = storageService;
        this.quotaService = quotaService;
    }

    @Transactional
    public Project createProject(UUID userId, ApiDtos.CreateProjectRequest req) {
        Project p = new Project();
        p.setUserId(userId);
        p.setTitle(req.title().trim());
        p.setDescription(req.description() != null ? req.description().trim() : null);
        if (req.projectType() != null && !req.projectType().isBlank()) {
            try {
                p.setProjectType(Enums.ProjectType.valueOf(req.projectType().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw ApiException.badRequest("INVALID_PROJECT_TYPE", "Invalid project type.");
            }
        }
        return projectRepository.save(p);
    }

    public Page<Project> listProjects(UUID userId, String search, String type, String status, Pageable pageable) {
        if (search != null && !search.isBlank()) {
            return projectRepository.findByUserIdAndTitleContainingIgnoreCase(userId, search.trim(), pageable);
        }
        Enums.ProjectType pt = parseType(type);
        Enums.ProjectStatus ps = parseStatus(status);
        if (pt != null && ps != null) {
            return projectRepository.findByUserIdAndProjectTypeAndLatestStatus(userId, pt, ps, pageable);
        }
        if (pt != null) {
            return projectRepository.findByUserIdAndProjectType(userId, pt, pageable);
        }
        if (ps != null) {
            return projectRepository.findByUserIdAndLatestStatus(userId, ps, pageable);
        }
        return projectRepository.findByUserId(userId, pageable);
    }

    public Project getOwnedProject(UUID projectId, UUID userId) {
        return projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> ApiException.notFound("Project not found."));
    }

    public ApiDtos.ProjectDetailDto getProjectDetails(UUID projectId, UUID userId) {
        Project project = getOwnedProject(projectId, userId);
        List<GeneratedVideo> videos = videoRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        Map<UUID, GeneratedVideo> videoByJob = videos.stream()
                .collect(Collectors.toMap(GeneratedVideo::getJobId, Function.identity(), (a, b) -> a));

        List<GenerationJob> jobs = jobRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        List<ApiDtos.GenerationJobDto> jobDtos = jobs.stream()
                .map(j -> toJobDto(j, videoByJob.get(j.getId())))
                .toList();
        List<ApiDtos.GeneratedVideoDto> videoDtos = videos.stream()
                .map(this::toVideoDto)
                .toList();

        return new ApiDtos.ProjectDetailDto(toDto(project), jobDtos, videoDtos);
    }

    @Transactional
    public Project updateProject(UUID projectId, UUID userId, ApiDtos.UpdateProjectRequest req) {
        Project p = getOwnedProject(projectId, userId);
        p.setTitle(req.title().trim());
        if (req.description() != null) {
            p.setDescription(req.description().trim());
        }
        return projectRepository.save(p);
    }

    @Transactional
    public void deleteProject(UUID projectId, UUID userId) {
        Project p = getOwnedProject(projectId, userId);
        List<GeneratedVideo> videos = videoRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        long freedBytes = 0L;
        for (GeneratedVideo v : videos) {
            storageService.deleteObject(v.getStoragePath());
            if (v.getThumbnailStoragePath() != null) {
                storageService.deleteObject(v.getThumbnailStoragePath());
            }
            freedBytes += v.getFileSizeBytes();
        }
        if (freedBytes > 0) {
            quotaService.adjustStorageBytes(userId, null, -freedBytes, Enums.UsageType.STORAGE_DELETE);
        }
        projectRepository.delete(p);
    }

    public ApiDtos.ProjectDto toDto(Project p) {
        String thumbUrl = p.getThumbnailStoragePath() != null
                ? "/api/projects/" + p.getId() + "/thumbnail"
                : null;
        return new ApiDtos.ProjectDto(
                p.getId().toString(),
                p.getTitle(),
                p.getDescription(),
                p.getProjectType().name(),
                p.getLatestStatus().name(),
                thumbUrl,
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    public ApiDtos.GeneratedVideoDto toVideoDto(GeneratedVideo v) {
        return new ApiDtos.GeneratedVideoDto(
                v.getId().toString(),
                v.getProjectId().toString(),
                v.getJobId().toString(),
                v.getMimeType(),
                v.getFileSizeBytes(),
                v.getDurationSeconds(),
                v.getWidth(),
                v.getHeight(),
                v.getAspectRatio(),
                v.isHasAudio(),
                v.isDemoOutput(),
                "/api/videos/" + v.getId() + "/stream",
                v.getThumbnailStoragePath() != null ? "/api/videos/" + v.getId() + "/thumbnail" : null,
                v.getCreatedAt()
        );
    }

    public ApiDtos.GenerationJobDto toJobDto(GenerationJob j, GeneratedVideo video) {
        return new ApiDtos.GenerationJobDto(
                j.getId().toString(),
                j.getProjectId().toString(),
                j.getSourceAssetId() != null ? j.getSourceAssetId().toString() : null,
                j.getJobType().name(),
                j.getProviderId(),
                j.getProviderJobId(),
                j.isDemoMode(),
                j.getPrompt(),
                j.getStyle(),
                j.getAspectRatio(),
                j.getDurationSeconds(),
                j.getQuality(),
                j.getMotionIntensity(),
                j.getStatus().name(),
                j.getProgressPercent(),
                j.getStageMessage(),
                j.getErrorCode(),
                j.getErrorMessage(),
                j.getAttemptCount(),
                video != null ? toVideoDto(video) : null,
                j.getCreatedAt(),
                j.getUpdatedAt(),
                j.getCompletedAt()
        );
    }

    private Enums.ProjectType parseType(String type) {
        if (type == null || type.isBlank() || "ALL".equalsIgnoreCase(type)) return null;
        try {
            return Enums.ProjectType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Enums.ProjectStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) return null;
        try {
            return Enums.ProjectStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
