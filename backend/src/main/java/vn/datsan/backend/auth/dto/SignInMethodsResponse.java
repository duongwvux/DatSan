package vn.datsan.backend.auth.dto;

import java.util.List;

/**
 * Cách đăng nhập của tài khoản hiện tại. Tách khỏi /users/me (thiết kế mục 10) để
 * trang hồ sơ biết có nên hiện form đổi mật khẩu hay không (mục 9: tài khoản chỉ có Google).
 */
public record SignInMethodsResponse(
    boolean hasPassword,
    List<String> providers
) {
}
