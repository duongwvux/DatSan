package vn.datsan.backend.offer.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.offer.dto.AnnouncementResponse;
import vn.datsan.backend.offer.dto.CreateAnnouncementRequest;
import vn.datsan.backend.offer.dto.CreateDiscountCodeRequest;
import vn.datsan.backend.offer.dto.DiscountCodeResponse;
import vn.datsan.backend.offer.service.AnnouncementService;
import vn.datsan.backend.offer.service.DiscountCodeService;

/** UC-14: chủ sân đăng ký mã giảm giá và gửi thông báo/khuyến mãi chờ quản trị viên duyệt. */
@RestController
@RequestMapping("/api/v1/owner")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerOfferController {
    private final DiscountCodeService discountCodes;
    private final AnnouncementService announcements;

    @GetMapping("/discount-codes")
    public PageResponse<DiscountCodeResponse> discountCodes(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return discountCodes.ownerList(UUID.fromString(jwt.getSubject()), page, size);
    }

    @PostMapping("/discount-codes")
    public ResponseEntity<DiscountCodeResponse> createDiscountCode(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateDiscountCodeRequest request
    ) {
        DiscountCodeResponse created = discountCodes.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.created(URI.create("/api/v1/owner/discount-codes/" + created.id())).body(created);
    }

    @GetMapping("/announcements")
    public PageResponse<AnnouncementResponse> announcements(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return announcements.ownerList(UUID.fromString(jwt.getSubject()), page, size);
    }

    @PostMapping("/announcements")
    public ResponseEntity<AnnouncementResponse> createAnnouncement(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateAnnouncementRequest request
    ) {
        AnnouncementResponse created = announcements.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.created(URI.create("/api/v1/owner/announcements/" + created.id())).body(created);
    }
}
