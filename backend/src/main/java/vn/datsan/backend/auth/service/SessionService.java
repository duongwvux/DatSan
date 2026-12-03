package vn.datsan.backend.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.entity.AuthSession;
import vn.datsan.backend.auth.entity.RefreshToken;
import vn.datsan.backend.auth.repository.AuthSessionRepository;
import vn.datsan.backend.auth.repository.RefreshTokenRepository;
import vn.datsan.backend.auth.security.JwtService;
import vn.datsan.backend.auth.security.OpaqueTokenService;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Phiên DatSan: một phiên là một họ refresh token, có hạn tuyệt đối tính từ lúc
 * đăng nhập. Rotation không kéo dài hạn này.
 */
@Service
@RequiredArgsConstructor
public class SessionService {
    private static final Logger audit = LoggerFactory.getLogger("AUDIT.auth");

    public static final String REASON_LOGOUT = "LOGOUT";
    public static final String REASON_REFRESH_REUSE = "REFRESH_REUSE";
    public static final String REASON_ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String REASON_PASSWORD_RESET = "PASSWORD_RESET";
    public static final String REASON_PASSWORD_CHANGED = "PASSWORD_CHANGED";

    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final UserAccountService users;
    private final OpaqueTokenService opaqueTokens;
    private final JwtService jwtService;
    private final AuthProperties properties;
    private final Clock clock;

    /**
     * @param refreshToken token gốc, chỉ để đặt vào cookie HttpOnly
     * @param sessionExpiresAt hạn cuối của phiên, dùng làm hạn cookie
     */
    public record IssuedSession(
        String accessToken,
        long expiresInSeconds,
        String refreshToken,
        Instant sessionExpiresAt
    ) {
    }

    /** Tạo phiên mới sau khi danh tính đã được xác minh (mật khẩu hoặc Google). */
    @Transactional
    public IssuedSession create(UUID userId) {
        Instant now = clock.instant();

        AuthSession session = sessions.save(
            new AuthSession(userId, now, now.plus(properties.sessionTtl()))
        );

        String rawToken = opaqueTokens.generate();

        refreshTokens.save(new RefreshToken(
            session.getId(),
            opaqueTokens.hash(rawToken),
            now,
            session.getExpiresAt()
        ));

        return issued(session, rawToken);
    }

    /**
     * Đổi refresh token lấy cặp token mới. Token đã dùng mà bị gửi lại thì thu hồi
     * cả phiên. Việc thu hồi phải được commit dù request bị từ chối.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public IssuedSession rotate(String rawToken) {
        Instant now = clock.instant();

        RefreshToken current = refreshTokens
            .findForUpdateByTokenHash(opaqueTokens.hash(rawToken))
            .orElseThrow(SessionService::invalidToken);

        AuthSession session = sessions.findById(current.getSessionId())
            .orElseThrow(SessionService::invalidToken);

        if (current.isConsumed()) {
            if (session.getRevokedAt() == null) {
                session.revoke(now, REASON_REFRESH_REUSE);
                audit.warn(
                    "refresh_reuse_detected sessionId={} userId={}",
                    session.getId(),
                    session.getUserId()
                );
            }

            throw invalidToken();
        }

        if (session.getRevokedAt() != null) {
            throw invalidToken();
        }

        if (current.isExpiredAt(now) || !session.isActiveAt(now)) {
            throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "TOKEN_EXPIRED",
                "Phiên đăng nhập đã hết hạn."
            );
        }

        User user = users.findById(session.getUserId())
            .orElseThrow(SessionService::invalidToken);

        if (!user.isActive()) {
            session.revoke(now, REASON_ACCOUNT_LOCKED);

            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Tài khoản đã bị khóa."
            );
        }

        String nextRawToken = opaqueTokens.generate();

        // Token mới giữ nguyên hạn cuối của phiên.
        RefreshToken next = refreshTokens.save(new RefreshToken(
            session.getId(),
            opaqueTokens.hash(nextRawToken),
            now,
            session.getExpiresAt()
        ));

        current.consume(now, next.getId());

        return issued(session, nextRawToken);
    }

    /**
     * Thu hồi phiên chứa refresh token này, kể cả khi token đã bị rotate.
     * Token không tồn tại thì bỏ qua: logout là idempotent.
     */
    @Transactional
    public void logout(String rawToken) {
        Instant now = clock.instant();

        refreshTokens.findByTokenHash(opaqueTokens.hash(rawToken))
            .flatMap(token -> sessions.findById(token.getSessionId()))
            .filter(session -> session.getRevokedAt() == null)
            .ifPresent(session -> {
                session.revoke(now, REASON_LOGOUT);
                audit.info(
                    "logout sessionId={} userId={}",
                    session.getId(),
                    session.getUserId()
                );
            });
    }

    /**
     * Thu hồi mọi phiên của người dùng. Dùng khi đặt lại/đổi mật khẩu và khi admin
     * khóa tài khoản (gọi cùng transaction với thao tác khóa).
     */
    @Transactional
    public void revokeAllForUser(UUID userId, String reason) {
        int revoked = sessions.revokeAllForUser(userId, clock.instant(), reason);

        audit.info("sessions_revoked userId={} reason={} count={}", userId, reason, revoked);
    }

    /** Phiên còn hiệu lực tại thời điểm hiện tại; dùng để kiểm tra mỗi request Bearer. */
    @Transactional(readOnly = true)
    public Optional<AuthSession> findActive(UUID sessionId) {
        Instant now = clock.instant();

        return sessions.findById(sessionId)
            .filter(session -> session.isActiveAt(now));
    }

    private IssuedSession issued(AuthSession session, String rawRefreshToken) {
        JwtService.AccessToken accessToken = jwtService.issue(
            session.getUserId(),
            session.getId(),
            session.getExpiresAt()
        );

        return new IssuedSession(
            accessToken.value(),
            accessToken.expiresInSeconds(),
            rawRefreshToken,
            session.getExpiresAt()
        );
    }

    private static ApiException invalidToken() {
        return new ApiException(
            HttpStatus.UNAUTHORIZED,
            "INVALID_TOKEN",
            "Phiên đăng nhập không hợp lệ."
        );
    }
}
