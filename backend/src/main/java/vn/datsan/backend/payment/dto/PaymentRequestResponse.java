package vn.datsan.backend.payment.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.payment.entity.PaymentRequest;
import vn.datsan.backend.payment.entity.PaymentRequestStatus;
import vn.datsan.backend.payment.service.VnpayResponseCodes;

/**
 * Khớp {@code PaymentRequest} của frontend: một lần thanh toán qua cổng VNPAY.
 *
 * @param paymentUrl    link sang trang thanh toán VNPAY; chỉ có khi {@code status} là PENDING
 * @param status        PENDING chờ thanh toán, PAID đã trừ tiền, FAILED không thành công (thanh toán lại
 *                      bằng yêu cầu mới), EXPIRED đã quá hạn giữ chỗ mà chưa có kết quả
 * @param resultMessage lý do không thành công, để hiển thị khi {@code status} là FAILED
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
        String status = switch (request.getStatus()) {
            case SUCCEEDED -> "PAID";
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
            request.getStatus() == PaymentRequestStatus.FAILED
                ? VnpayResponseCodes.describe(request.getResponseCode())
                : null,
            request.getExpiresAt(),
            request.getCreatedAt()
        );
    }
}
