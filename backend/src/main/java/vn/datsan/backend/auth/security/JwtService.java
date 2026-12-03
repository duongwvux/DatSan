package vn.datsan.backend.auth.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;

/** Phát access JWT của DatSan. JWT chỉ mang định danh; quyền luôn đọc từ DB. */
@Component
@RequiredArgsConstructor
public class JwtService {
    public static final String CLAIM_SESSION_ID = "sid";

    private final JwtEncoder encoder;
    private final AuthProperties properties;
    private final Clock clock;

    public record AccessToken(String value, long expiresInSeconds) {
    }

    /** Hạn của JWT không vượt quá hạn cuối của phiên. */
    public AccessToken issue(UUID userId, UUID sessionId, Instant sessionExpiresAt) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());

        if (expiresAt.isAfter(sessionExpiresAt)) {
            expiresAt = sessionExpiresAt;
        }

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
            .keyId(properties.jwt().keyId())
            .build();

        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(properties.jwt().issuer())
            .audience(List.of(properties.jwt().audience()))
            .subject(userId.toString())
            .claim(CLAIM_SESSION_ID, sessionId.toString())
            .issuedAt(now)
            .expiresAt(expiresAt)
            .id(UUID.randomUUID().toString())
            .build();

        String value = encoder
            .encode(JwtEncoderParameters.from(header, claims))
            .getTokenValue();

        return new AccessToken(value, Duration.between(now, expiresAt).toSeconds());
    }
}
