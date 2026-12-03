package vn.datsan.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.entity.OneTimeToken;
import vn.datsan.backend.auth.repository.OneTimeTokenRepository;
import vn.datsan.backend.auth.security.OpaqueTokenService;
import vn.datsan.backend.common.exception.ApiException;

/** Token một lần cho xác thực email và đặt lại mật khẩu; DB chỉ lưu hash. */
@Service
@RequiredArgsConstructor
public class OneTimeTokenService {
    private final OneTimeTokenRepository tokens;
    private final OpaqueTokenService opaqueTokens;
    private final Clock clock;

    /**
     * Phát token mới và vô hiệu các token cùng mục đích còn hiệu lực.
     *
     * @return token gốc để gửi cho người dùng; không lưu ở đâu khác
     */
    @Transactional
    public String issue(
            UUID userId,
            OneTimeToken.Purpose purpose,
            String targetEmail,
            Duration ttl
    ) {
        Instant now = clock.instant();

        tokens.invalidateActive(userId, purpose, now);

        String rawToken = opaqueTokens.generate();

        tokens.save(new OneTimeToken(
            userId,
            purpose,
            opaqueTokens.hash(rawToken),
            targetEmail,
            now,
            now.plus(ttl)
        ));

        return rawToken;
    }

    /** Có token cùng mục đích vừa được phát trong khoảng cooldown hay không. */
    @Transactional(readOnly = true)
    public boolean issuedWithin(UUID userId, OneTimeToken.Purpose purpose, Duration cooldown) {
        Instant threshold = clock.instant().minus(cooldown);

        return tokens.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(userId, purpose)
            .map(token -> token.getCreatedAt().isAfter(threshold))
            .orElse(false);
    }

    /**
     * Tiêu thụ token. Sai, sai mục đích, hết hạn hoặc đã dùng đều trả cùng một lỗi.
     *
     * @param invalidCode mã lỗi 400 theo mục đích của token
     */
    @Transactional
    public OneTimeToken consume(
            String rawToken,
            OneTimeToken.Purpose purpose,
            String invalidCode
    ) {
        Instant now = clock.instant();

        OneTimeToken token = tokens
            .findForUpdateByTokenHash(opaqueTokens.hash(rawToken))
            .orElseThrow(() -> invalid(invalidCode));

        if (token.getPurpose() != purpose
                || token.isConsumed()
                || token.isExpiredAt(now)) {
            throw invalid(invalidCode);
        }

        token.consume(now);

        return token;
    }

    public static ApiException invalid(String code) {
        return new ApiException(
            HttpStatus.BAD_REQUEST,
            code,
            "Liên kết không hợp lệ hoặc đã hết hạn."
        );
    }
}
