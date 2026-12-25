package ai.vidora.service;

import ai.vidora.domain.Profile;
import ai.vidora.domain.UserQuota;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.repository.ProfileRepository;
import ai.vidora.repository.UserQuotaRepository;
import ai.vidora.security.SupabaseJwtVerifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final UserQuotaRepository quotaRepository;
    private final AdminSettingsService adminSettingsService;

    public ProfileService(
            ProfileRepository profileRepository,
            UserQuotaRepository quotaRepository,
            AdminSettingsService adminSettingsService
    ) {
        this.profileRepository = profileRepository;
        this.quotaRepository = quotaRepository;
        this.adminSettingsService = adminSettingsService;
    }

    @Transactional
    public Profile getOrProvisionProfile(SupabaseJwtVerifier.VerifiedClaims claims) {
        Profile profile = profileRepository.findById(claims.userId()).orElseGet(() -> {
            Profile p = new Profile();
            p.setId(claims.userId());
            p.setEmail(claims.email());
            p.setFullName(claims.fullName() != null && !claims.fullName().isBlank()
                    ? claims.fullName()
                    : claims.email().split("@")[0]);
            p.setEmailVerified(claims.emailVerified());
            return profileRepository.save(p);
        });

        boolean changed = false;
        if (claims.email() != null && !claims.email().equalsIgnoreCase(profile.getEmail())) {
            profile.setEmail(claims.email());
            changed = true;
        }
        if (claims.emailVerified() && !profile.isEmailVerified()) {
            profile.setEmailVerified(true);
            changed = true;
        }
        profile.setLastActiveAt(Instant.now());
        if (changed || profile.getLastActiveAt() != null) {
            profile = profileRepository.save(profile);
        }

        ensureUserQuota(profile.getId());
        return profile;
    }

    @Transactional
    public UserQuota ensureUserQuota(UUID userId) {
        return quotaRepository.findById(userId).orElseGet(() -> {
            UserQuota q = new UserQuota();
            q.setUserId(userId);
            q.setDailyT2vLimit(adminSettingsService.getInt("default_daily_t2v_limit", 5));
            q.setDailyI2vLimit(adminSettingsService.getInt("default_daily_i2v_limit", 5));
            q.setMaxConcurrentJobs(adminSettingsService.getInt("default_max_concurrent_jobs", 2));
            q.setMaxStorageBytes(adminSettingsService.getLong("default_max_storage_bytes", 524_288_000L));
            q.setUsedStorageBytes(0L);
            return quotaRepository.save(q);
        });
    }

    public Profile getById(UUID userId) {
        return profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User profile not found."));
    }

    @Transactional
    public Profile updateProfile(UUID userId, ApiDtos.UpdateProfileRequest request) {
        Profile profile = getById(userId);
        if (request.fullName() != null) {
            profile.setFullName(request.fullName().trim());
        }
        if (request.avatarUrl() != null) {
            profile.setAvatarUrl(request.avatarUrl().trim());
        }
        return profileRepository.save(profile);
    }

    public ApiDtos.ProfileDto toDto(Profile p) {
        return new ApiDtos.ProfileDto(
                p.getId().toString(),
                p.getEmail(),
                p.getFullName(),
                p.getAvatarUrl(),
                p.getRole().name(),
                p.getStatus().name(),
                p.isEmailVerified(),
                p.getLastActiveAt(),
                p.getCreatedAt()
        );
    }
}
