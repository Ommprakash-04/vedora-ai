package ai.vidora.controller;

import ai.vidora.domain.Profile;
import ai.vidora.dto.ApiDtos;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.ProfileService;
import ai.vidora.service.QuotaService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final ProfileService profileService;
    private final QuotaService quotaService;

    public AuthController(ProfileService profileService, QuotaService quotaService) {
        this.profileService = profileService;
        this.quotaService = quotaService;
    }

    @GetMapping("/me")
    public ApiDtos.ApiResponse<Map<String, Object>> me(@AuthenticationPrincipal AuthenticatedUser user) {
        Profile profile = profileService.getById(user.id());
        ApiDtos.QuotaSummaryDto quota = quotaService.getSummary(user.id());
        return ApiDtos.ApiResponse.ok(Map.of(
                "profile", profileService.toDto(profile),
                "quota", quota
        ));
    }
}
