package ai.vidora.controller;

import ai.vidora.domain.Project;
import ai.vidora.dto.ApiDtos;
import ai.vidora.exception.ApiException;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.ProjectService;
import ai.vidora.service.storage.StorageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final StorageService storageService;

    public ProjectController(ProjectService projectService, StorageService storageService) {
        this.projectService = projectService;
        this.storageService = storageService;
    }

    @GetMapping
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.ProjectDto>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        String safeSort = switch (sortBy) {
            case "title", "updatedAt", "createdAt" -> sortBy;
            default -> "createdAt";
        };
        Sort sort = "asc".equalsIgnoreCase(sortDir) ? Sort.by(safeSort).ascending() : Sort.by(safeSort).descending();
        Page<Project> projects = projectService.listProjects(
                user.id(), search, type, status,
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), sort)
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(projects.map(projectService::toDto)));
    }

    @PostMapping
    public ApiDtos.ApiResponse<ApiDtos.ProjectDto> create(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ApiDtos.CreateProjectRequest req
    ) {
        Project created = projectService.createProject(user.id(), req);
        return ApiDtos.ApiResponse.ok(projectService.toDto(created), "Project created.");
    }

    @GetMapping("/{id}")
    public ApiDtos.ApiResponse<ApiDtos.ProjectDetailDto> detail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        return ApiDtos.ApiResponse.ok(projectService.getProjectDetails(id, user.id()));
    }

    @PatchMapping("/{id}")
    public ApiDtos.ApiResponse<ApiDtos.ProjectDto> update(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @Valid @RequestBody ApiDtos.UpdateProjectRequest req
    ) {
        Project updated = projectService.updateProject(id, user.id(), req);
        return ApiDtos.ApiResponse.ok(projectService.toDto(updated), "Project updated.");
    }

    @DeleteMapping("/{id}")
    public ApiDtos.ApiResponse<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        projectService.deleteProject(id, user.id());
        return ApiDtos.ApiResponse.ok(null, "Project deleted.");
    }

    @GetMapping("/{id}/thumbnail")
    public ResponseEntity<byte[]> thumbnail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        Project p = projectService.getOwnedProject(id, user.id());
        if (p.getThumbnailStoragePath() == null) {
            throw ApiException.notFound("Project thumbnail not found.");
        }
        byte[] bytes = storageService.downloadBytes(p.getThumbnailStoragePath());
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(bytes);
    }
}
