package vn.datsan.backend.payment.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.datsan.backend.payment.entity.ContactedParty;

/** Quản trị viên ghi kết quả xử lý khoản hoàn quá hạn (B-10). */
public record RefundResolutionRequest(
        @NotBlank(message = "Vui lòng ghi kết quả xử lý.")
        @Size(max = 2000, message = "Kết quả xử lý tối đa 2000 ký tự.")
        String note,

        @NotNull(message = "Vui lòng chọn các bên đã liên hệ.")
        List<@NotNull ContactedParty> contactedParties
) {
}
