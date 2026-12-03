package vn.datsan.backend.auth.event;

/** Yêu cầu gửi email chứa token một lần; chỉ được xử lý sau khi transaction commit. */
public record AuthMailRequested(Type type, String email, String rawToken) {

    public enum Type {
        EMAIL_VERIFICATION,
        PASSWORD_RESET
    }

    // Không in token nếu event bị ghi log.
    @Override
    public String toString() {
        return "AuthMailRequested[type=" + type + "]";
    }
}
