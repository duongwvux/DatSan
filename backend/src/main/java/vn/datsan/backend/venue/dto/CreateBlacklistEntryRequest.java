package vn.datsan.backend.venue.dto;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBlacklistEntryRequest(
        @NotBlank(message = "Vui lòng nhập mã tài khoản thành viên.")
        @Size(max = 40, message = "Mã tài khoản tối đa 40 ký tự.")
        String memberAccountCode,
        UUID relatedBookingId,
        @Size(max = 50, message = "Mã đơn tối đa 50 ký tự.")
        String relatedBookingCode,
        @Min(value = 0, message = "Số tiền nợ không được âm.")
        long debtAmount,
        @NotBlank(message = "Vui lòng nhập lý do.")
        @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason
) {
}
