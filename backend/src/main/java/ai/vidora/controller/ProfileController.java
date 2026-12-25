package ai.vidora.controller;

import ai.vidora.domain.Profile;
import ai.vidora.domain.UsageRecord;
import ai.vidora.dto.ApiDtos;
import ai.vidora.repository.UsageRecordRepository;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.ProfileService;
import ai.vidora.service.QuotaService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ProfileController {

    private final ProfileService profileService;
    private final QuotaService quotaService;
    private final UsageRecordRepository usageRecordRepository;

    public ProfileController(
            ProfileService profileService,
            QuotaService quotaService,
            UsageRecordRepository usageRecordRepository
    ) {
        this.profileService = profileService;
        this.quotaService = quotaService;
        this.usageRecordRepository = usageRecordRepository;
    }

    @GetMapping("/profile")
    public ApiDtos.ApiResponse<ApiDtos.ProfileDto> getProfile(@AuthenticationPrincipal AuthenticatedUser user) {
        Profile p = profileService.getById(user.id());
        return ApiDtos.ApiResponse.ok(profileService.toDto(p));
    }

    @PatchMapping("/profile")
    public ApiDtos.ApiResponse<ApiDtos.ProfileDto> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ApiDtos.UpdateProfileRequest req
    ) {
        Profile updated = profileService.updateProfile(user.id(), req);
        return ApiDtos.ApiResponse.ok(profileService.toDto(updated), "Profile updated.");
    }

    @GetMapping("/usage")
    public ApiDtos.ApiResponse<Map<String, Object>> getUsage(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        ApiDtos.QuotaSummaryDto summary = quotaService.getSummary(user.id());
        Page<UsageRecord> history = usageRecordRepository.findByUserIdOrderByCreatedAtDesc(
                user.id(),
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)))
        );
        return ApiDtos.ApiResponse.ok(Map.of(
                "quota", summary,
                "records", ApiDtos.PageResponse.from(history)
        ));
    }
}
