package vn.datsan.backend.payment.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.common.web.PageParams;
import vn.datsan.backend.common.web.PageResponse;
import vn.datsan.backend.payment.dto.CompleteRefundRequest;
import vn.datsan.backend.payment.dto.RefundListItemResponse;
import vn.datsan.backend.payment.entity.RefundStatus;
import vn.datsan.backend.payment.service.RefundService;

/** Chủ sân xem khoản cần hoàn của địa điểm mình và xác nhận đã hoàn (B-09). */
@RestController
@RequestMapping("/api/v1/owner/refunds")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class OwnerRefundController {
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private final RefundService refunds;

    @GetMapping
    public PageResponse<RefundListItemResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) RefundStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageParams.of(page, size);
        return refunds.ownerList(UUID.fromString(jwt.getSubject()), status, page, size);
    }

    /** Bắt buộc header Idempotency-Key dạng UUID (mục 5.2). */
    @PostMapping("/{refundId}/completions")
    public RefundListItemResponse complete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID refundId,
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
            @Valid @RequestBody CompleteRefundRequest request
    ) {
        return refunds.ownerComplete(UUID.fromString(jwt.getSubject()), refundId, request, parseKey(idempotencyKey));
    }

    static UUID parseKey(String value) {
        if (value == null || value.isBlank()) {
            throw keyError("REQUIRED", "Thiếu header Idempotency-Key.");
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException ex) {
            throw keyError("INVALID_FORMAT", "Idempotency-Key phải là UUID.");
        }
    }

    private static BusinessValidationException keyError(String code, String message) {
        return new BusinessValidationException(List.of(new FieldErrorResponse(IDEMPOTENCY_KEY, code, message)));
    }
}
