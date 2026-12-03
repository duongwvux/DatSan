package vn.datsan.backend.user.service;

import java.util.Locale;

/**
 * Một quy tắc chuẩn hóa email duy nhất cho đăng ký, đăng nhập và khóa tạm.
 * Chỉ trim và lowercase; không bỏ dấu chấm hay phần +tag.
 */
public final class EmailNormalizer {
    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
