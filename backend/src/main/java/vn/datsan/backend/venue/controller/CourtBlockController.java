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
import vn.datsan.backend.venue.dto.CourtBlockResponse;
import vn.datsan.backend.venue.dto.CreateBlockRequest;
import vn.datsan.backend.venue.service.CourtBlockService;

/** UC-11: Khóa lịch bảo trì / sự cố của chủ sân. */
@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class CourtBlockController {
    private final CourtBlockService blocks;

    @GetMapping("/courts/{courtId}/blocks")
    public PageResponse<CourtBlockResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return blocks.list(UUID.fromString(jwt.getSubject()), courtId, PageParams.of(page, size));
    }

    @PostMapping("/courts/{courtId}/blocks")
    public ResponseEntity<CourtBlockResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @Valid @RequestBody CreateBlockRequest request
    ) {
        CourtBlockResponse created = blocks.create(UUID.fromString(jwt.getSubject()), courtId, request);
        return ResponseEntity
                .created(URI.create("/api/v1/owner/blocks/" + created.id()))
                .body(created);
    }

    @DeleteMapping("/blocks/{blockId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID blockId
    ) {
        blocks.delete(UUID.fromString(jwt.getSubject()), blockId);
        return ResponseEntity.noContent().build();
    }
}
