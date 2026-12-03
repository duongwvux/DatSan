package vn.datsan.backend.auth.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.service.AuthMailer;

/**
 * Gửi email sau khi commit: tài khoản/token đã được ghi nhận dù việc gửi thất bại,
 * khi đó người dùng dùng chức năng gửi lại.
 */
@Component
@RequiredArgsConstructor
public class AuthMailListener {
    private static final Logger log = LoggerFactory.getLogger(AuthMailListener.class);

    private final AuthMailer mailer;
    private final AuthProperties properties;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMailRequested(AuthMailRequested event) {
        try {
            // Token nằm ở fragment nên không bị gửi lên server qua URL hay Referer.
            switch (event.type()) {
                case EMAIL_VERIFICATION -> mailer.sendEmailVerification(
                    event.email(),
                    properties.publicBaseUrl() + "/verify-email#token=" + event.rawToken()
                );
                case PASSWORD_RESET -> mailer.sendPasswordReset(
                    event.email(),
                    properties.publicBaseUrl() + "/reset-password#token=" + event.rawToken()
                );
            }
        } catch (RuntimeException ex) {
            // Chỉ ghi loại lỗi: message của thư viện mail có thể chứa nội dung thư.
            log.error(
                "Failed to send auth email: type={}, error={}",
                event.type(),
                ex.getClass().getName()
            );
        }
    }
}
