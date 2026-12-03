package vn.datsan.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body chỉ có email: gửi lại link xác thực và yêu cầu đặt lại mật khẩu. */
public record EmailRequest(
    @NotBlank @Email @Size(max = 254)
    String email
) {
}
