package vn.datsan.backend.auth.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.entity.OneTimeToken;
import vn.datsan.backend.auth.entity.PasswordCredential;
import vn.datsan.backend.auth.event.AuthMailRequested;
import vn.datsan.backend.auth.repository.PasswordCredentialRepository;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/** Quên mật khẩu và đổi mật khẩu. Cả hai đều thu hồi mọi phiên của người dùng. */
@Service
@RequiredArgsConstructor
public class PasswordService {
    private static final String INVALID_TOKEN_CODE = "PASSWORD_RESET_TOKEN_INVALID";

    private final UserAccountService users;
    private final PasswordCredentialRepository credentials;
    private final OneTimeTokenService oneTimeTokens;
    private final SessionService sessions;
    private final LoginAttemptService loginAttempts;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final AuthProperties properties;
    private final Clock clock;

    /**
     * Phát link đặt lại nếu tài khoản có mật khẩu local. Mọi trường hợp khác đều
     * im lặng để phản hồi không lộ email có tồn tại hay không. Tài khoản chỉ có
     * Google không được tạo mật khẩu qua đường này.
     */
    @Transactional
    public void requestReset(String email) {
        users.findByEmail(email)
            .filter(User::isActive)
            .filter(user -> credentials.existsById(user.getId()))
            .filter(user -> !oneTimeTokens.issuedWithin(
                user.getId(),
                OneTimeToken.Purpose.PASSWORD_RESET,
                properties.resendCooldown()
            ))
            .ifPresent(user -> {
                String rawToken = oneTimeTokens.issue(
                    user.getId(),
                    OneTimeToken.Purpose.PASSWORD_RESET,
                    user.getNormalizedEmail(),
                    properties.passwordResetTtl()
                );

                events.publishEvent(new AuthMailRequested(
                    AuthMailRequested.Type.PASSWORD_RESET,
                    user.getEmail(),
                    rawToken
                ));
            });
    }

    /** Đặt lại mật khẩu bằng token; không tự cấp phiên và không mở khóa của admin. */
    @Transactional
    public void reset(String rawToken, String newPassword) {
        PasswordPolicy.validate(newPassword, "newPassword");

        OneTimeToken token = oneTimeTokens.consume(
            rawToken,
            OneTimeToken.Purpose.PASSWORD_RESET,
            INVALID_TOKEN_CODE
        );

        PasswordCredential credential = credentials.findById(token.getUserId())
            .orElseThrow(() -> OneTimeTokenService.invalid(INVALID_TOKEN_CODE));

        credential.changePassword(passwordEncoder.encode(newPassword), clock.instant());
        sessions.revokeAllForUser(token.getUserId(), SessionService.REASON_PASSWORD_RESET);

        // Chủ email đã chứng minh quyền sở hữu nên bỏ khóa tạm do sai mật khẩu.
        if (token.getTargetEmail() != null) {
            loginAttempts.reset(token.getTargetEmail());
        }
    }

    /** Đổi mật khẩu khi đã đăng nhập; thu hồi mọi phiên, kể cả phiên hiện tại. */
    @Transactional
    public void change(UUID userId, String currentPassword, String newPassword) {
        PasswordPolicy.validate(newPassword, "newPassword");

        PasswordCredential credential = credentials.findById(userId)
            .filter(found -> passwordEncoder.matches(currentPassword, found.getPasswordHash()))
            .orElseThrow(() -> new BusinessValidationException(List.of(
                new FieldErrorResponse(
                    "currentPassword",
                    "INVALID_VALUE",
                    "Mật khẩu hiện tại không đúng."
                )
            )));

        credential.changePassword(passwordEncoder.encode(newPassword), clock.instant());
        sessions.revokeAllForUser(userId, SessionService.REASON_PASSWORD_CHANGED);
    }
}
