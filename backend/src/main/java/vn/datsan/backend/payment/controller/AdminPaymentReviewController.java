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
import vn.datsan.backend.payment.dto.PaymentReviewRefundRequest;
import vn.datsan.backend.payment.dto.PaymentReviewResponse;
import vn.datsan.backend.payment.service.PaymentReviewService;

/** Quản trị viên hoàn các khoản thanh toán trễ hạn hoặc trả trùng (Q04). Giao diện do TV4 làm. */
@RestController
@RequestMapping("/api/v1/admin/payment-reviews")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPaymentReviewController {
    private final PaymentReviewService reviews;

    @GetMapping
    public PageResponse<PaymentReviewResponse> list(
            @RequestParam(defaultValue = "false") boolean refunded,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageParams.of(page, size);
        return reviews.list(refunded, page, size);
    }

    @PostMapping("/{transactionId}/refunds")
    public PaymentReviewResponse refund(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transactionId,
            @Valid @RequestBody PaymentReviewRefundRequest request
    ) {
        return reviews.markRefunded(UUID.fromString(jwt.getSubject()), transactionId, request);
    }
}
