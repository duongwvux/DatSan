package vn.datsan.backend.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bản thay thế khi chưa có dịch vụ email: ghi link ra log để thử luồng ở máy dev.
 * Link chứa token nên không được dùng bản này ở production.
 */
public class LoggingAuthMailer implements AuthMailer {
    private static final Logger log = LoggerFactory.getLogger(LoggingAuthMailer.class);

    @Override
    public void sendEmailVerification(String email, String link) {
        log.info("[DEV MAIL] Email verification link for {}: {}", email, link);
    }

    @Override
    public void sendPasswordReset(String email, String link) {
        log.info("[DEV MAIL] Password reset link for {}: {}", email, link);
    }
}
