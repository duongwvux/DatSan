package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.entity.PaymentRequestStatus;
import vn.datsan.backend.payment.entity.PaymentReviewReason;
import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.service.VnpayResponseCodes;

/**
 * Khớp {@code PaymentRequest} của frontend: một lần thanh toán qua cổng VNPAY.
 *
 * @param paymentUrl    link sang trang thanh toán VNPAY; chỉ có khi {@code status} là PENDING
 * @param status        PENDING chờ thanh toán, PAID đã trừ tiền và ghi nhận cho đơn, FAILED không thành công
 *                      (thanh toán lại bằng yêu cầu mới), EXPIRED đã quá hạn giữ chỗ mà chưa có kết quả,
 *                      REFUND_PENDING đã trừ tiền nhưng không ghi nhận cho đơn (về sau hạn giữ chỗ hoặc đơn đã
 *                      thanh toán trước đó) và đang chờ hoàn, REFUNDED khoản đó đã được hoàn
 * @param resultMessage giải thích để hiển thị khi {@code status} là FAILED, REFUND_PENDING hoặc REFUNDED
 * @param expiresAt     hạn giữ chỗ 5 phút; quá mốc này VNPAY không cho thanh toán
 */
public record PaymentRequestResponse(
        UUID id,
        UUID bookingId,
        String provider,
        long amount,
        String currency,
        String paymentUrl,
        String status,
        String resultMessage,
        Instant expiresAt,
        Instant createdAt
) {

    public static PaymentRequestResponse from(PaymentRequest request, Instant now) {
        return from(request, null, now);
    }

    /** @param transaction giao dịch của lần thanh toán này, nếu cổng đã báo trừ tiền */
    public static PaymentRequestResponse from(PaymentRequest request, PaymentTransaction transaction, Instant now) {
        boolean needsRefund = transaction != null && !transaction.isSucceeded();
        String status = switch (request.getStatus()) {
            case SUCCEEDED -> !needsRefund ? "PAID" : transaction.isRefunded() ? "REFUNDED" : "REFUND_PENDING";
            case FAILED -> "FAILED";
            case PENDING -> now.isBefore(request.getExpiresAt()) ? "PENDING" : "EXPIRED";
        };

        return new PaymentRequestResponse(
            request.getId(),
            request.getBookingId(),
            request.getProvider(),
            request.getAmountDue().longValueExact(),
            "VND",
            "PENDING".equals(status) ? request.getPaymentUrl() : null,
            status,
            resultMessage(request, needsRefund ? transaction : null),
            request.getExpiresAt(),
            request.getCreatedAt()
        );
    }

    private static String resultMessage(PaymentRequest request, PaymentTransaction refundable) {
        if (request.getStatus() == PaymentRequestStatus.FAILED) {
            return VnpayResponseCodes.describe(request.getResponseCode());
        }
        if (refundable == null) {
            return null;
        }
        if (refundable.isRefunded()) {
            return "Khoản thanh toán này đã được hoàn lại cho bạn.";
        }
        return refundable.getReviewReason() == PaymentReviewReason.DUPLICATE_PAYMENT
            ? "Đơn đã được thanh toán trước đó nên khoản này không được ghi nhận. Tiền sẽ được hoàn lại cho bạn."
            : "Thanh toán về sau khi đơn hết hạn giữ chỗ nên không được ghi nhận. Tiền sẽ được hoàn lại cho bạn.";
    }
}
