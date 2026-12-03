package vn.datsan.backend.user.service;

import java.util.Optional;
import java.util.regex.Pattern;

/** Chuẩn hóa số di động Việt Nam về dạng quốc tế +84xxxxxxxxx. */
public final class PhoneNormalizer {
    private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-()]");
    private static final Pattern INTERNATIONAL = Pattern.compile("\\+84\\d{9}");

    private PhoneNormalizer() {
    }

    /** Trả về rỗng nếu không phải số hợp lệ. */
    public static Optional<String> normalize(String phone) {
        if (phone == null) {
            return Optional.empty();
        }

        String digits = SEPARATORS.matcher(phone.trim()).replaceAll("");

        if (digits.startsWith("0")) {
            digits = "+84" + digits.substring(1);
        } else if (digits.startsWith("84")) {
            digits = "+" + digits;
        }

        return INTERNATIONAL.matcher(digits).matches()
            ? Optional.of(digits)
            : Optional.empty();
    }
}
