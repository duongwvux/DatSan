package vn.datsan.backend.payment.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Chủ sân xác nhận đã chuyển trả tiền cho thành viên (B-09). */
public record CompleteRefundRequest(
        @NotNull(message = "Vui lòng nhập số tiền đã hoàn.")
        @Positive(message = "Số tiền đã hoàn phải lớn hơn 0.")
        Long refundedAmount,

        @NotNull(message = "Vui lòng nhập thời điểm đã hoàn.")
        OffsetDateTime refundedAt,

        @NotBlank(message = "Vui lòng nhập mã tham chiếu chuyển khoản.")
        @Size(max = 120, message = "Mã tham chiếu tối đa 120 ký tự.")
        String transferReference,

        UUID proofFileId,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự.")
        String note
) {
}
