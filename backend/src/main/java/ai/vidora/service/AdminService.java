package ai.vidora.service;

import ai.vidora.domain.AdminSetting;
import ai.vidora.domain.Enums;
import ai.vidora.domain.GenerationJob;
import ai.vidora.domain.Profile;
import ai.vidora.domain.UserQuota;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.provider.ProviderRegistry;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.ProfileRepository;
import ai.vidora.repository.ProjectRepository;
import ai.vidora.repository.UserQuotaRepository;
import ai.vidora.service.media.MediaProcessingService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class AdminService {

    private final ProfileRepository profileRepository;
    private final ProjectRepository projectRepository;
    private final GenerationJobRepository jobRepository;
    private final UserQuotaRepository quotaRepository;
    private final ProfileService profileService;
    private final ProjectService projectService;
    private final GenerationService generationService;
    private final AdminSettingsService adminSettingsService;
    private final ProviderRegistry providerRegistry;
    private final MediaProcessingService mediaProcessingService;

    public AdminService(
            ProfileRepository profileRepository,
            ProjectRepository projectRepository,
            GenerationJobRepository jobRepository,
            UserQuotaRepository quotaRepository,
            ProfileService profileService,
            ProjectService projectService,
            GenerationService generationService,
            AdminSettingsService adminSettingsService,
            ProviderRegistry providerRegistry,
            MediaProcessingService mediaProcessingService
    ) {
        this.profileRepository = profileRepository;
        this.projectRepository = projectRepository;
        this.jobRepository = jobRepository;
        this.quotaRepository = quotaRepository;
        this.profileService = profileService;
        this.projectService = projectService;
        this.generationService = generationService;
        this.adminSettingsService = adminSettingsService;
        this.providerRegistry = providerRegistry;
        this.mediaProcessingService = mediaProcessingService;
    }

    public ApiDtos.AdminAnalyticsDto getAnalytics() {
        long totalUsers = profileRepository.count();
        long activeUsers = profileRepository.countByLastActiveAtAfter(Instant.now().minus(7, ChronoUnit.DAYS));
        long totalProjects = projectRepository.count();
        long totalJobs = jobRepository.count();
        long completedJobs = jobRepository.countByStatus(Enums.JobStatus.COMPLETED);
        long failedJobs = jobRepository.countByStatus(Enums.JobStatus.FAILED);
        long queued = jobRepository.countByStatus(Enums.JobStatus.QUEUED)
                + jobRepository.countByStatus(Enums.JobStatus.PROCESSING)
                + jobRepository.countByStatus(Enums.JobStatus.RENDERING);
        long storageUsed = quotaRepository.sumAllUsedStorageBytes();
        boolean ffmpegOk = mediaProcessingService.isHealthy();

        return new ApiDtos.AdminAnalyticsDto(
                totalUsers,
                activeUsers,
                totalProjects,
                totalJobs,
                completedJobs,
                failedJobs,
                queued,
                storageUsed,
                ffmpegOk,
                providerRegistry.getOverview().providers()
        );
    }

    public Page<ApiDtos.ProfileDto> listUsers(String search, Pageable pageable) {
        Page<Profile> page = (search != null && !search.isBlank())
                ? profileRepository.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(search.trim(), search.trim(), pageable)
                : profileRepository.findAll(pageable);
        return page.map(profileService::toDto);
    }

    @Transactional
    public ApiDtos.ProfileDto updateUser(UUID targetUserId, ApiDtos.AdminUpdateUserRequest req) {
        Profile p = profileRepository.findById(targetUserId)
                .orElseThrow(() -> ApiException.notFound("User not found."));
        if (req.role() != null) {
            p.setRole(Enums.UserRole.valueOf(req.role()));
        }
        if (req.status() != null) {
            p.setStatus(Enums.UserStatus.valueOf(req.status()));
        }
        return profileService.toDto(profileRepository.save(p));
    }

    public UserQuota getUserQuota(UUID userId) {
        return profileService.ensureUserQuota(userId);
    }

    @Transactional
    public UserQuota updateUserQuota(UUID userId, ApiDtos.AdminUpdateQuotaRequest req) {
        UserQuota quota = profileService.ensureUserQuota(userId);
        if (req.dailyT2vLimit() != null) quota.setDailyT2vLimit(req.dailyT2vLimit());
        if (req.dailyI2vLimit() != null) quota.setDailyI2vLimit(req.dailyI2vLimit());
        if (req.maxConcurrentJobs() != null) quota.setMaxConcurrentJobs(req.maxConcurrentJobs());
        if (req.maxStorageBytes() != null) quota.setMaxStorageBytes(req.maxStorageBytes());
        return quotaRepository.save(quota);
    }

    public Page<ApiDtos.GenerationJobDto> listAllJobs(Pageable pageable) {
        Page<GenerationJob> jobs = jobRepository.findAll(pageable);
        return jobs.map(generationService::toDtoWithVideo);
    }

    public List<AdminSetting> getSettings() {
        return adminSettingsService.listAll();
    }

    public AdminSetting updateSetting(String key, String value, UUID adminId) {
        return adminSettingsService.upsert(key, value, adminId);
    }
}
