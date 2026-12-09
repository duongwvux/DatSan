package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.payment.entity.PaymentReviewReason;

/**
 * Khoản khách đã trả qua cổng nhưng không làm đơn PAID (trả sau hạn giữ chỗ, trả trùng), để quản trị
 * viên hoàn lại. {@code refund} null nghĩa là chưa hoàn.
 */
public record PaymentReviewResponse(
        UUID transactionId,
        UUID bookingId,
        String bookingCode,
        String bookingStatus,
        String venueName,
        String courtName,
        Instant startsAt,
        Member member,
        long amount,
        PaymentReviewReason reason,
        String provider,
        String gatewayTransactionRef,
        String bankCode,
        String bankTransactionNo,
        Instant paidAt,
        Instant receivedAt,
        Refund refund
) {

    /** Người cần nhận lại tiền. */
    public record Member(String fullName, String email, String phone) {
    }

    public record Refund(String note, Instant refundedAt) {
    }
}
