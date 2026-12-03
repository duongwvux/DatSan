package vn.datsan.backend.auth.security;

import java.util.List;
import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.entity.AuthSession;
import vn.datsan.backend.auth.service.SessionService;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Chạy sau khi chữ ký và claims của JWT đã hợp lệ. Mỗi request đều kiểm tra lại
 * trong DB rằng phiên còn hiệu lực và tài khoản không bị khóa, rồi nạp quyền hiện
 * hành. Nhờ vậy logout, đổi mật khẩu, khóa tài khoản và thay đổi vai trò có hiệu
 * lực ngay ở request kế tiếp mà không phải chờ JWT hết hạn.
 */
@Component
@RequiredArgsConstructor
public class SessionJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {
    private final SessionService sessions;
    private final UserAccountService users;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId;
        UUID sessionId;

        try {
            userId = UUID.fromString(jwt.getSubject());
            sessionId = UUID.fromString(jwt.getClaimAsString(JwtService.CLAIM_SESSION_ID));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidBearerTokenException("Malformed token claims");
        }

        User user = users.findById(userId)
            .orElseThrow(() -> new InvalidBearerTokenException("Unknown user"));

        // Kiểm tra khóa trước để phiên bị thu hồi do khóa vẫn trả ACCOUNT_LOCKED.
        if (!user.isActive()) {
            throw new AccountLockedException();
        }

        AuthSession session = sessions.findActive(sessionId)
            .orElseThrow(() -> new InvalidBearerTokenException("Session not active"));

        if (!session.getUserId().equals(userId)) {
            throw new InvalidBearerTokenException("Session mismatch");
        }

        List<SimpleGrantedAuthority> authorities = user.getRoles().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
            .toList();

        return new JwtAuthenticationToken(jwt, authorities, userId.toString());
    }
}
