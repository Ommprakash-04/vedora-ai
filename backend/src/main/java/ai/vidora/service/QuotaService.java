package ai.vidora.service;

import ai.vidora.domain.Enums;
import ai.vidora.domain.UsageRecord;
import ai.vidora.domain.UserQuota;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.repository.GenerationJobRepository;
import ai.vidora.repository.UsageRecordRepository;
import ai.vidora.repository.UserQuotaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class QuotaService {

    private static final List<Enums.JobStatus> ACTIVE_STATUSES = List.of(
            Enums.JobStatus.QUEUED,
            Enums.JobStatus.PROCESSING,
            Enums.JobStatus.RENDERING
    );

    private final UserQuotaRepository quotaRepository;
    private final UsageRecordRepository usageRecordRepository;
    private final GenerationJobRepository jobRepository;
    private final ProfileService profileService;

    public QuotaService(
            UserQuotaRepository quotaRepository,
            UsageRecordRepository usageRecordRepository,
            GenerationJobRepository jobRepository,
            ProfileService profileService
    ) {
        this.quotaRepository = quotaRepository;
        this.usageRecordRepository = usageRecordRepository;
        this.jobRepository = jobRepository;
        this.profileService = profileService;
    }

    public ApiDtos.QuotaSummaryDto getSummary(UUID userId) {
        UserQuota quota = profileService.ensureUserQuota(userId);
        LocalDate today = LocalDate.now();
        long t2vUsed = usageRecordRepository.sumUnitsForUserAndDateAndType(userId, today, Enums.UsageType.TEXT_TO_VIDEO);
        long i2vUsed = usageRecordRepository.sumUnitsForUserAndDateAndType(userId, today, Enums.UsageType.IMAGE_TO_VIDEO);
        long activeJobs = jobRepository.countByUserIdAndStatusIn(userId, ACTIVE_STATUSES);

        return new ApiDtos.QuotaSummaryDto(
                quota.getDailyT2vLimit(),
                t2vUsed,
                quota.getDailyI2vLimit(),
                i2vUsed,
                quota.getMaxConcurrentJobs(),
                activeJobs,
                quota.getMaxStorageBytes(),
                quota.getUsedStorageBytes()
        );
    }

    public void checkCanSubmitGeneration(UUID userId, Enums.JobType jobType) {
        UserQuota quota = profileService.ensureUserQuota(userId);
        long activeJobs = jobRepository.countByUserIdAndStatusIn(userId, ACTIVE_STATUSES);
        if (activeJobs >= quota.getMaxConcurrentJobs()) {
            throw ApiException.tooManyRequests(
                    "CONCURRENCY_LIMIT_REACHED",
                    "You already have " + activeJobs + " active video jobs. Wait for one to finish before starting another."
            );
        }

        LocalDate today = LocalDate.now();
        if (jobType == Enums.JobType.TEXT_TO_VIDEO) {
            long used = usageRecordRepository.sumUnitsForUserAndDateAndType(userId, today, Enums.UsageType.TEXT_TO_VIDEO);
            if (used >= quota.getDailyT2vLimit()) {
                throw ApiException.tooManyRequests(
                        "DAILY_QUOTA_EXCEEDED",
                        "Daily Text-to-Video quota reached (" + used + "/" + quota.getDailyT2vLimit() + "). Resets at UTC midnight."
                );
            }
        } else {
            long used = usageRecordRepository.sumUnitsForUserAndDateAndType(userId, today, Enums.UsageType.IMAGE_TO_VIDEO);
            if (used >= quota.getDailyI2vLimit()) {
                throw ApiException.tooManyRequests(
                        "DAILY_QUOTA_EXCEEDED",
                        "Daily Image-to-Video quota reached (" + used + "/" + quota.getDailyI2vLimit() + "). Resets at UTC midnight."
                );
            }
        }

        if (quota.getUsedStorageBytes() >= quota.getMaxStorageBytes()) {
            throw ApiException.tooManyRequests(
                    "STORAGE_QUOTA_EXCEEDED",
                    "Storage limit reached. Delete unused projects or assets to free space."
            );
        }
    }

    public void checkStorageForUpload(UUID userId, long incomingBytes) {
        UserQuota quota = profileService.ensureUserQuota(userId);
        if (quota.getUsedStorageBytes() + incomingBytes > quota.getMaxStorageBytes()) {
            throw ApiException.tooManyRequests(
                    "STORAGE_QUOTA_EXCEEDED",
                    "Uploading this file would exceed your storage quota."
            );
        }
    }

    @Transactional
    public void recordGenerationUsage(UUID userId, UUID jobId, Enums.JobType jobType) {
        UsageRecord record = new UsageRecord();
        record.setUserId(userId);
        record.setJobId(jobId);
        record.setUsageType(jobType == Enums.JobType.TEXT_TO_VIDEO
                ? Enums.UsageType.TEXT_TO_VIDEO
                : Enums.UsageType.IMAGE_TO_VIDEO);
        record.setUnits(1);
        record.setUsageDate(LocalDate.now());
        usageRecordRepository.save(record);
    }

    @Transactional
    public void adjustStorageBytes(UUID userId, UUID jobId, long bytesDelta, Enums.UsageType usageType) {
        UserQuota quota = profileService.ensureUserQuota(userId);
        long updated = Math.max(0L, quota.getUsedStorageBytes() + bytesDelta);
        quota.setUsedStorageBytes(updated);
        quotaRepository.save(quota);

        UsageRecord record = new UsageRecord();
        record.setUserId(userId);
        record.setJobId(jobId);
        record.setUsageType(usageType);
        record.setUnits(1);
        record.setBytesDelta(bytesDelta);
        record.setUsageDate(LocalDate.now());
        usageRecordRepository.save(record);
    }
}
