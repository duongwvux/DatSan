package vn.datsan.backend.payment.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.dto.PaymentRequestResponse;
import vn.datsan.backend.payment.service.PaymentRequestService;

/** Chủ đơn lấy mã VietQR để chuyển khoản (UC-06). */
@RestController
@RequestMapping("/api/v1/bookings/{bookingId}/payment-requests")
@RequiredArgsConstructor
public class PaymentRequestController {
    private final PaymentRequestService payments;

    /** Tạo mới trả 201; đã có thì trả 200 với đúng yêu cầu cũ. */
    @PostMapping
    public ResponseEntity<PaymentRequestResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID bookingId
    ) {
        PaymentRequestService.Result result = payments.create(bookingId, UUID.fromString(jwt.getSubject()));

        if (!result.created()) {
            return ResponseEntity.ok(result.response());
        }

        return ResponseEntity
            .created(URI.create("/api/v1/bookings/" + bookingId + "/payment-requests/current"))
            .body(result.response());
    }

    @GetMapping("/current")
    public PaymentRequestResponse current(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bookingId) {
        return payments.current(bookingId, UUID.fromString(jwt.getSubject()));
    }
}
