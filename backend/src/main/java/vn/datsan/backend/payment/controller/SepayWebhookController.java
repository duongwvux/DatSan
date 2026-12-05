package vn.datsan.backend.payment.controller;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.dto.SepayWebhookPayload;
import vn.datsan.backend.payment.service.SepayWebhookService;

/**
 * Webhook SePay, xác thực bằng API key chứ không dùng JWT. Mọi giao dịch đã ghi nhận (kể cả cần
 * xem lại hay gửi lặp) đều trả {@code {"success": true}} để SePay không gửi lại.
 */
@RestController
@RequiredArgsConstructor
public class SepayWebhookController {
    public static final String PATH = "/api/v1/payments/sepay/webhook";

    private final SepayWebhookService webhooks;

    @PostMapping(PATH)
    public ResponseEntity<Map<String, Object>> receive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody SepayWebhookPayload payload
    ) {
        if (!webhooks.isAuthorized(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }

        SepayWebhookService.Outcome outcome = webhooks.handle(payload);
        return ResponseEntity.ok(Map.of("success", true, "outcome", outcome.name()));
    }
}
