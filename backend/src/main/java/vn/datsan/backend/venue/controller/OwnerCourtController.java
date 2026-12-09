package vn.datsan.backend.venue.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.venue.dto.CourtResponse;
import vn.datsan.backend.venue.dto.CreateCourtRequest;
import vn.datsan.backend.venue.dto.SetOpeningHoursRequest;
import vn.datsan.backend.venue.dto.UpdateCourtRequest;
import vn.datsan.backend.venue.service.OwnerCourtService;

/** UC-10 / UC-11: Quản lý sân con và giờ mở cửa của chủ sân. */
@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerCourtController {
    private final OwnerCourtService courts;

    @GetMapping("/venue/courts")
    public PageResponse<CourtResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return courts.list(UUID.fromString(jwt.getSubject()), PageParams.of(page, size));
    }

    @PostMapping("/venue/courts")
    public ResponseEntity<CourtResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCourtRequest request
    ) {
        CourtResponse created = courts.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity
                .created(URI.create("/api/v1/owner/courts/" + created.id()))
                .body(created);
    }

    @PatchMapping("/courts/{courtId}")
    public CourtResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @Valid @RequestBody UpdateCourtRequest request
    ) {
        return courts.update(UUID.fromString(jwt.getSubject()), courtId, request);
    }

    @PutMapping("/courts/{courtId}/opening-hours")
    public CourtResponse setOpeningHours(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID courtId,
            @Valid @RequestBody SetOpeningHoursRequest request
    ) {
        return courts.setOpeningHours(UUID.fromString(jwt.getSubject()), courtId, request);
    }
}
