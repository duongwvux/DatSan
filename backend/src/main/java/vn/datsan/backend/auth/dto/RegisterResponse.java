package vn.datsan.backend.auth.dto;

/** Đăng ký thành công: chờ xác thực email, không kèm token. */
public record RegisterResponse(String status, String email) {

    public static RegisterResponse pendingVerification(String email) {
        return new RegisterResponse("PENDING_EMAIL_VERIFICATION", email);
    }
}
