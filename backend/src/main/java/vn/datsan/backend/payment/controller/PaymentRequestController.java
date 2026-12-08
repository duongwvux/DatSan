package vn.datsan.backend.payment.controller;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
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

/** Chủ đơn lấy link thanh toán VNPAY (UC-06). */
@RestController
@RequestMapping("/api/v1/bookings/{bookingId}/payment-requests")
@RequiredArgsConstructor
public class PaymentRequestController {
    private final PaymentRequestService payments;

    /** Mỗi lần gọi tạo một lần thanh toán mới (201) với link VNPAY riêng. */
    @PostMapping
    public ResponseEntity<PaymentRequestResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID bookingId,
            HttpServletRequest request
    ) {
        PaymentRequestResponse created = payments.create(
            bookingId, UUID.fromString(jwt.getSubject()), clientIp(request));

        return ResponseEntity
            .created(URI.create("/api/v1/bookings/" + bookingId + "/payment-requests/current"))
            .body(created);
    }

    @GetMapping("/current")
    public PaymentRequestResponse current(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bookingId) {
        return payments.current(bookingId, UUID.fromString(jwt.getSubject()));
    }

    /**
     * IP người mua gửi cho VNPAY ({@code vnp_IpAddr}). Sau proxy, địa chỉ này đã lấy từ
     * X-Forwarded-For nhờ {@code server.forward-headers-strategy}. Chạy ở máy thì là loopback IPv6.
     */
    private static String clientIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();

        if (ip == null || ip.isBlank() || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return "127.0.0.1";
        }

        return ip.length() > 45 ? ip.substring(0, 45) : ip;
    }
}
