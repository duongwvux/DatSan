package vn.datsan.backend.auth.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.datsan.backend.user.entity.Gender;

/**
 * Trường đăng ký theo Q03. Không có roles/status: tài khoản mới luôn là MEMBER.
 * Độ dài mật khẩu do PasswordPolicy kiểm tra; số điện thoại và độ tuổi do RegistrationService kiểm tra.
 */
public record RegisterRequest(
    @NotBlank @Size(min = 2, max = 100)
    String fullName,

    @NotNull
    Gender gender,

    @NotNull
    LocalDate dateOfBirth,

    @NotBlank @Size(max = 255)
    String contactAddress,

    @NotBlank @Email @Size(max = 254)
    String email,

    @NotBlank @Size(max = 30)
    String phone,

    @NotBlank
    String password
) {

}
