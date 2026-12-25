package ai.vidora.controller;

import ai.vidora.domain.AdminSetting;
import ai.vidora.domain.UserQuota;
import ai.vidora.dto.ApiDtos;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/analytics")
    public ApiDtos.ApiResponse<ApiDtos.AdminAnalyticsDto> analytics() {
        return ApiDtos.ApiResponse.ok(adminService.getAnalytics());
    }

    @GetMapping("/users")
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.ProfileDto>> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var result = adminService.listUsers(
                search,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending())
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(result));
    }

    @PatchMapping("/users/{id}")
    public ApiDtos.ApiResponse<ApiDtos.ProfileDto> updateUser(
            @PathVariable UUID id,
            @Valid @RequestBody ApiDtos.AdminUpdateUserRequest req
    ) {
        return ApiDtos.ApiResponse.ok(adminService.updateUser(id, req), "User updated.");
    }

    @GetMapping("/users/{id}/quota")
    public ApiDtos.ApiResponse<UserQuota> getUserQuota(@PathVariable UUID id) {
        return ApiDtos.ApiResponse.ok(adminService.getUserQuota(id));
    }

    @PutMapping("/users/{id}/quota")
    public ApiDtos.ApiResponse<UserQuota> updateUserQuota(
            @PathVariable UUID id,
            @Valid @RequestBody ApiDtos.AdminUpdateQuotaRequest req
    ) {
        return ApiDtos.ApiResponse.ok(adminService.updateUserQuota(id, req), "User quota updated.");
    }

    @GetMapping("/jobs")
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.GenerationJobDto>> listAllJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        var result = adminService.listAllJobs(
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending())
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(result));
    }

    @GetMapping("/settings")
    public ApiDtos.ApiResponse<List<AdminSetting>> listSettings() {
        return ApiDtos.ApiResponse.ok(adminService.getSettings());
    }

    @PutMapping("/settings/{key}")
    public ApiDtos.ApiResponse<AdminSetting> updateSetting(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String key,
            @Valid @RequestBody ApiDtos.AdminSettingUpdateRequest req
    ) {
        return ApiDtos.ApiResponse.ok(adminService.updateSetting(key, req.settingValue(), admin.id()), "Setting saved.");
    }
}
