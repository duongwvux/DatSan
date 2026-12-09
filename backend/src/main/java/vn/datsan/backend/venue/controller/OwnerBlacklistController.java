package vn.datsan.backend.venue.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.venue.dto.BlacklistEntryResponse;
import vn.datsan.backend.venue.dto.CreateBlacklistEntryRequest;
import vn.datsan.backend.venue.service.BlacklistService;

/** UC-15: Danh sách đen thành viên tại địa điểm của chủ sân. */
@RestController
@RequestMapping("/api/v1/owner/blacklist-entries")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerBlacklistController {
    private final BlacklistService blacklist;

    @GetMapping
    public PageResponse<BlacklistEntryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeRemoved,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return blacklist.list(UUID.fromString(jwt.getSubject()), includeRemoved, PageParams.of(page, size));
    }

    @PostMapping
    public ResponseEntity<BlacklistEntryResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateBlacklistEntryRequest request
    ) {
        BlacklistEntryResponse created = blacklist.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity
                .created(URI.create("/api/v1/owner/blacklist-entries/" + created.id()))
                .body(created);
    }

    @DeleteMapping("/{entryId}")
    public ResponseEntity<Void> remove(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID entryId
    ) {
        blacklist.remove(UUID.fromString(jwt.getSubject()), entryId);
        return ResponseEntity.noContent().build();
    }
}
