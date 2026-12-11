package vn.datsan.backend.user.controller;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.user.dto.UploadedFileResponse;
import vn.datsan.backend.user.entity.FilePurpose;
import vn.datsan.backend.user.service.UploadService;

@RestController
@RequestMapping("/api/v1/uploads")
@RequiredArgsConstructor
public class UploadController {
    private final UploadService uploads;

    /** Người đã đăng nhập tải một tệp (multipart: {@code file}, {@code purpose}). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public UploadedFileResponse upload(
            @AuthenticationPrincipal Jwt jwt,
            @RequestPart("file") MultipartFile file,
            @RequestParam("purpose") FilePurpose purpose
    ) {
        return UploadedFileResponse.from(
            uploads.upload(UUID.fromString(jwt.getSubject()), file, purpose)
        );
    }

    /**
     * Công khai để thẻ {@code <img>} và link tải hoạt động (không gắn được header Bearer);
     * quyền với tệp riêng tư do {@link UploadService#open} kiểm tra.
     */
    @GetMapping("/{fileId}")
    public ResponseEntity<Resource> download(
            @PathVariable UUID fileId,
            @RequestParam(name = "key", required = false) String key,
            Authentication authentication
    ) {
        UUID viewerId = null;
        boolean admin = false;

        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            viewerId = UUID.fromString(jwt.getSubject());
            admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        }

        UploadService.Download download = uploads.open(fileId, key, viewerId, admin);

        CacheControl cache = download.file().isPrivate()
            ? CacheControl.noStore().cachePrivate()
            : CacheControl.maxAge(Duration.ofDays(7)).cachePublic();

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(download.file().getMimeType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                .filename(download.file().getOriginalName(), StandardCharsets.UTF_8)
                .build()
                .toString())
            .header("X-Content-Type-Options", "nosniff")
            .cacheControl(cache)
            .body(download.content());
    }
}
