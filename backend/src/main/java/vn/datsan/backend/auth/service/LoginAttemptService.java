package vn.datsan.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.entity.LoginAttempt;
import vn.datsan.backend.auth.repository.LoginAttemptRepository;

/**
 * Đếm sai mật khẩu và khóa tạm theo email đã chuẩn hóa. Mỗi thao tác ghi chạy trong
 * transaction riêng để không bị rollback cùng exception của luồng đăng nhập.
 */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {
    private final LoginAttemptRepository attempts;
    private final AuthProperties properties;
    private final Clock clock;

    /** Số giây còn lại của khóa tạm; rỗng nếu không bị khóa. */
    @Transactional(readOnly = true)
    public Optional<Long> secondsUntilUnlocked(String normalizedEmail) {
        Instant now = clock.instant();

        return attempts.findById(normalizedEmail)
            .filter(attempt -> attempt.isLockedAt(now))
            .map(attempt -> secondsBetween(now, attempt.getLockedUntil()));
    }

    /**
     * Ghi nhận một lần sai mật khẩu.
     *
     * @return số giây khóa nếu lần sai này làm tài khoản bị khóa tạm
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<Long> recordFailure(String normalizedEmail) {
        Instant now = clock.instant();

        LoginAttempt attempt = attempts.findForUpdate(normalizedEmail)
            .orElseGet(() -> new LoginAttempt(normalizedEmail, now));

        attempt.recordFailure(
            now,
            properties.login().maxFailures(),
            properties.login().lockDuration()
        );

        attempts.saveAndFlush(attempt);

        return attempt.isLockedAt(now)
            ? Optional.of(secondsBetween(now, attempt.getLockedUntil()))
            : Optional.empty();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reset(String normalizedEmail) {
        attempts.deleteByEmail(normalizedEmail);
    }

    private static long secondsBetween(Instant now, Instant until) {
        // Làm tròn lên để client không thử lại sớm hơn thời điểm mở khóa.
        return Math.max(1, Duration.between(now, until).plusMillis(999).toSeconds());
    }
}
