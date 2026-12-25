package ai.vidora.controller;

import ai.vidora.domain.UploadedAsset;
import ai.vidora.dto.ApiDtos;
import ai.vidora.security.AuthenticatedUser;
import ai.vidora.service.AssetService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiDtos.ApiResponse<ApiDtos.UploadedAssetDto> upload(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam("file") MultipartFile file
    ) {
        UploadedAsset asset = assetService.uploadImage(user.id(), file);
        return ApiDtos.ApiResponse.ok(assetService.toDto(asset), "Image uploaded to private storage.");
    }

    @GetMapping
    public ApiDtos.ApiResponse<ApiDtos.PageResponse<ApiDtos.UploadedAssetDto>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var result = assetService.listUserAssets(
                user.id(),
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), Sort.by("createdAt").descending())
        );
        return ApiDtos.ApiResponse.ok(ApiDtos.PageResponse.from(result.map(assetService::toDto)));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> content(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        UploadedAsset asset = assetService.getOwnedAsset(id, user.id());
        byte[] bytes = assetService.loadAssetBytes(id, user.id());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(asset.getMimeType()))
                .body(bytes);
    }

    @DeleteMapping("/{id}")
    public ApiDtos.ApiResponse<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id
    ) {
        assetService.deleteAsset(id, user.id());
        return ApiDtos.ApiResponse.ok(null, "Asset deleted.");
    }
}
