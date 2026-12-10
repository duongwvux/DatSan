package vn.datsan.backend.user;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

/** Tạo tài khoản trực tiếp trong DB cho test của module user và report. */
public final class UserTestData {
    /** Đầu tệp PNG và PDF hợp lệ đủ để qua bước nhận diện loại tệp. */
    public static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
    public static final byte[] PDF = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

    private UserTestData() {
    }

    public static UUID insertUser(JdbcTemplate jdbc, String... roles) {
        return insertUserWithPhone(jdbc, null, roles);
    }

    public static UUID insertUserWithPhone(JdbcTemplate jdbc, String phone, String... roles) {
        UUID id = UUID.randomUUID();
        String suffix = id.toString().substring(0, 8);
        String email = "tv5-" + suffix + "@example.com";

        jdbc.update("""
            insert into users (id, account_code, full_name, email, normalized_email, phone, status,
                created_at, updated_at)
            values (?, ?, ?, ?, ?, ?, 'ACTIVE', now(), now())
            """, id, "TK" + suffix.toUpperCase(), "Người dùng " + suffix, email, email, phone);
        for (String role : roles) {
            jdbc.update("insert into user_roles (user_id, role) values (?, ?)", id, role);
        }
        return id;
    }

    /** Số di động ngẫu nhiên dạng +849xxxxxxxx để không trùng giữa các test. */
    public static String randomPhone() {
        return "+849" + String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000));
    }
}
