package vn.datsan.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Không có roles/status: tài khoản mới luôn là PLAYER. Độ dài mật khẩu do PasswordPolicy kiểm tra. */
public record RegisterRequest(
    @NotBlank @Size(min = 2, max = 100)
    String fullName,

    @NotBlank @Email @Size(max = 254)
    String email,

    @NotBlank @Size(max = 30)
    String phone,

    @NotBlank
    String password
) {

}
