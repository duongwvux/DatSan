package vn.datsan.backend.offer.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.offer.dto.AnnouncementResponse;
import vn.datsan.backend.offer.dto.ContentDecisionRequest;
import vn.datsan.backend.offer.dto.DiscountCodeResponse;
import vn.datsan.backend.offer.entity.ContentStatus;
import vn.datsan.backend.offer.service.AnnouncementService;
import vn.datsan.backend.offer.service.DiscountCodeService;

/** UC-19: quản trị viên xem và duyệt mã giảm giá, thông báo của chủ sân. */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOfferController {
    private final DiscountCodeService discountCodes;
    private final AnnouncementService announcements;

    /** {@code status} mặc định PENDING. */
    @GetMapping("/discount-codes")
    public PageResponse<DiscountCodeResponse> discountCodes(
            @RequestParam(required = false) ContentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return discountCodes.adminList(status, page, size);
    }

    @PostMapping("/discount-codes/{codeId}/decisions")
    public DiscountCodeResponse decideDiscountCode(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID codeId,
            @Valid @RequestBody ContentDecisionRequest request
    ) {
        return discountCodes.decide(UUID.fromString(jwt.getSubject()), codeId, request);
    }

    /** {@code status} mặc định PENDING. */
    @GetMapping("/announcements")
    public PageResponse<AnnouncementResponse> announcements(
            @RequestParam(required = false) ContentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return announcements.adminList(status, page, size);
    }

    @PostMapping("/announcements/{announcementId}/decisions")
    public AnnouncementResponse decideAnnouncement(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID announcementId,
            @Valid @RequestBody ContentDecisionRequest request
    ) {
        return announcements.decide(UUID.fromString(jwt.getSubject()), announcementId, request);
    }
}
