package vn.datsan.backend.auth.oauth2;

/** Google xác minh thành công nhưng DatSan không tạo phiên; mang mã an toàn để redirect. */
public class OAuth2LoginRejectedException extends RuntimeException {
    private final String code;

    public OAuth2LoginRejectedException(String code) {
        super(code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
