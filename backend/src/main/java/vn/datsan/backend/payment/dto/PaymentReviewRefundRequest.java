package vn.datsan.backend.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Quản trị viên ghi nhận đã hoàn một khoản thanh toán trễ hạn hoặc trả trùng. */
public record PaymentReviewRefundRequest(
        @NotBlank(message = "Vui lòng ghi cách đã hoàn tiền, ví dụ mã giao dịch chuyển trả.")
        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự.")
        String note
) {
}
