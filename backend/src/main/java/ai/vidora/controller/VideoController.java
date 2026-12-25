package ai.vidora.controller;

import ai.vidora.domain.GeneratedVideo;
import ai.vidora.dto.ApiDtos;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.ProjectService;
import ai.vidora.service.VideoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/videos")
public class VideoController {

    private final VideoService videoService;
    private final ProjectService projectService;

    public VideoController(VideoService videoService, ProjectService projectService) {
        this.videoService = videoService;
        this.projectService = projectService;
    }

    @GetMapping
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.GeneratedVideoDto>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        var result = videoService.listUserVideos(
                user.id(),
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), Sort.by("createdAt").descending())
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(result.map(projectService::toVideoDto)));
    }

    @GetMapping("/{id}/download")
    public ApiDtos.ApiResponse<Map<String, Object>> downloadInfo(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        return ApiDtos.ApiResponse.ok(videoService.createSecureDownloadInfo(id, user.id()));
    }

    @GetMapping("/{id}/stream")
    public ResponseEntity<byte[]> stream(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean download
    ) {
        GeneratedVideo video = videoService.getOwnedVideo(id, user.id());
        byte[] bytes = videoService.loadVideoBytes(id, user.id());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(video.getMimeType()));
        headers.setContentLength(bytes.length);
        if (download) {
            headers.setContentDisposition(ContentDisposition.attachment().filename("vidora-" + id + ".mp4").build());
        } else {
            headers.setContentDisposition(ContentDisposition.inline().filename("vidora-" + id + ".mp4").build());
        }
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @GetMapping("/{id}/thumbnail")
    public ResponseEntity<byte[]> thumbnail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        byte[] bytes = videoService.loadThumbnailBytes(id, user.id());
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(bytes);
    }
}
