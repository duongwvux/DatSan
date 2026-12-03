package vn.datsan.backend.auth.security;

import org.springframework.security.core.AuthenticationException;

/** JWT hợp lệ nhưng tài khoản đã bị admin khóa; được trả thành 403 ACCOUNT_LOCKED. */
public class AccountLockedException extends AuthenticationException {

    public AccountLockedException() {
        super("Account locked");
    }
}
