package ai.vidora.controller;

import ai.vidora.dto.ApiDtos;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.GenerationService;
import ai.vidora.service.JobEventHub;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class GenerationController {

    private final GenerationService generationService;
    private final JobEventHub jobEventHub;

    public GenerationController(GenerationService generationService, JobEventHub jobEventHub) {
        this.generationService = generationService;
        this.jobEventHub = jobEventHub;
    }

    @PostMapping("/generation/text-to-video")
    public ApiDtos.ApiResponse<ApiDtos.GenerationJobDto> textToVideo(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ApiDtos.TextToVideoRequest req
    ) {
        ApiDtos.GenerationJobDto job = generationService.submitTextToVideo(user.id(), req, idempotencyKey);
        return ApiDtos.ApiResponse.ok(job, "Text-to-Video job queued.");
    }

    @PostMapping("/generation/image-to-video")
    public ApiDtos.ApiResponse<ApiDtos.GenerationJobDto> imageToVideo(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ApiDtos.ImageToVideoRequest req
    ) {
        ApiDtos.GenerationJobDto job = generationService.submitImageToVideo(user.id(), req, idempotencyKey);
        return ApiDtos.ApiResponse.ok(job, "Image-to-Video job queued.");
    }

    @GetMapping("/jobs")
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.GenerationJobDto>> listJobs(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        var result = generationService.listUserJobs(
                user.id(),
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), Sort.by("createdAt").descending())
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(result));
    }

    @GetMapping("/jobs/{id}")
    public ApiDtos.ApiResponse<ApiDtos.GenerationJobDto> getJob(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        return ApiDtos.ApiResponse.ok(generationService.getJob(id, user.id()));
    }

    @GetMapping(value = "/jobs/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamJob(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        ApiDtos.GenerationJobDto snapshot = generationService.getJob(id, user.id());
        return jobEventHub.subscribe(id, snapshot);
    }

    @PostMapping("/jobs/{id}/cancel")
    public ApiDtos.ApiResponse<ApiDtos.GenerationJobDto> cancelJob(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        return ApiDtos.ApiResponse.ok(generationService.cancelJob(id, user.id()), "Job cancelled.");
    }

    @PostMapping("/jobs/{id}/retry")
    public ApiDtos.ApiResponse<ApiDtos.GenerationJobDto> retryJob(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        return ApiDtos.ApiResponse.ok(generationService.retryJob(id, user.id()), "Job re-queued.");
    }
}
