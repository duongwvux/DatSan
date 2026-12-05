package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.payment.entity.PaymentRequest;

/**
 * Khớp {@code PaymentRequest} của frontend. Số tài khoản được trả đầy đủ vì đây là yêu cầu
 * thanh toán của chính đơn (mục 7).
 *
 * @param status  PENDING khi còn nhận tiền, PAID khi đơn đã thanh toán, EXPIRED khi quá hạn
 * @param expiresAt hạn giữ chỗ 5 phút; sau mốc này giao diện ẩn mã QR
 */
public record PaymentRequestResponse(
        UUID id,
        UUID bookingId,
        long amount,
        String currency,
        String transferContent,
        String bankName,
        String accountNumber,
        String accountHolder,
        String qrImageUrl,
        String status,
        Instant expiresAt,
        Instant createdAt
) {

    public static PaymentRequestResponse from(PaymentRequest request, String status) {
        return new PaymentRequestResponse(
            request.getId(),
            request.getBookingId(),
            request.getAmountDue().longValueExact(),
            "VND",
            request.getTransferReference(),
            request.getBankName(),
            request.getAccountNumber(),
            request.getAccountHolder(),
            request.getQrPayload(),
            status,
            request.getHoldDeadline(),
            request.getCreatedAt()
        );
    }
}
