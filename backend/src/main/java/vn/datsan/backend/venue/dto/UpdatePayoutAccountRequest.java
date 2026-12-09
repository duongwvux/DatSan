package vn.datsan.backend.venue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdatePayoutAccountRequest(
        @NotBlank(message = "Vui lòng nhập tên ngân hàng.")
        @Size(max = 150, message = "Tên ngân hàng tối đa 150 ký tự.")
        String bankName,
        @Pattern(regexp = "^\\d{6,10}$", message = "Mã BIN ngân hàng không hợp lệ.")
        String bankBin,
        @NotBlank(message = "Vui lòng nhập số tài khoản.")
        @Pattern(regexp = "^\\d{6,20}$", message = "Số tài khoản gồm 6 đến 20 chữ số.")
        String accountNumber,
        @NotBlank(message = "Vui lòng nhập tên chủ tài khoản.")
        @Size(max = 180, message = "Tên chủ tài khoản tối đa 180 ký tự.")
        String accountHolder
) {
}
