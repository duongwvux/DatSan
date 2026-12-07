package vn.datsan.backend.payment.controller;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.dto.RefundResponse;
import vn.datsan.backend.payment.service.RefundService;

/** Thành viên (chủ đơn) xác nhận đã nhận tiền hoàn. */
@RestController
@RequiredArgsConstructor
public class RefundController {
    private final RefundService refunds;

    @PostMapping("/api/v1/refunds/{refundId}/member-confirmations")
    public RefundResponse confirmReceived(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID refundId) {
        return refunds.memberConfirm(UUID.fromString(jwt.getSubject()), refundId);
    }
}
