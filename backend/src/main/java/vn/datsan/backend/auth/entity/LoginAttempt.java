package vn.datsan.backend.auth.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/**
 * Bộ đếm sai mật khẩu theo email đã chuẩn hóa, áp dụng cả với email không tồn tại.
 * Tách khỏi trạng thái LOCKED do admin đặt trên User.
 */
@Getter
@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

    @Id
    @Column(name = "normalized_email", nullable = false, updatable = false, length = 254)
    private String normalizedEmail;

    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LoginAttempt() {
        // JPA
    }

    public LoginAttempt(String normalizedEmail, Instant now) {
        this.normalizedEmail = Objects.requireNonNull(normalizedEmail, "normalizedEmail");
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * Ghi nhận một lần sai. Đủ ngưỡng thì đặt khóa tạm. Khóa cũ đã hết hạn thì
     * bắt đầu chu kỳ đếm mới.
     */
    public void recordFailure(Instant now, int maxFailures, Duration lockDuration) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            this.lockedUntil = null;
            this.failedCount = 0;
        }

        this.failedCount++;
        this.updatedAt = now;

        if (failedCount >= maxFailures) {
            this.lockedUntil = now.plus(lockDuration);
        }
    }
}
