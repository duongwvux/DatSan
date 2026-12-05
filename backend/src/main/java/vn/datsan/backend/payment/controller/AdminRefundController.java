package vn.datsan.backend.payment.controller;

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
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.payment.dto.RefundListItemResponse;
import vn.datsan.backend.payment.dto.RefundResolutionRequest;
import vn.datsan.backend.payment.service.RefundService;

/** Quản trị viên xử lý khoản hoàn quá hạn (UC-20, B-10). */
@RestController
@RequestMapping("/api/v1/admin/refunds")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRefundController {
    private final RefundService refunds;

    @GetMapping
    public PageResponse<RefundListItemResponse> list(
            @RequestParam(defaultValue = "false") boolean escalated,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageParams.of(page, size);
        return refunds.adminList(escalated, page, size);
    }

    @PostMapping("/{refundId}/resolutions")
    public RefundListItemResponse resolve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID refundId,
            @Valid @RequestBody RefundResolutionRequest request
    ) {
        return refunds.adminResolve(UUID.fromString(jwt.getSubject()), refundId, request);
    }
}
