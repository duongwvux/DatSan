package vn.datsan.backend.auth.oauth2;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.entity.OAuthIdentity;
import vn.datsan.backend.auth.repository.OAuthIdentityRepository;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Ánh xạ danh tính Google đã được xác minh sang User DatSan. Nhận diện bằng
 * (issuer, subject), không bằng email, và không tự gộp tài khoản theo email.
 */
@Service
@RequiredArgsConstructor
public class GoogleLoginService {
    private final OAuthIdentityRepository identities;
    private final UserAccountService users;
    private final Clock clock;

    /** Dữ liệu lấy từ ID token đã được Spring Security xác minh. */
    public record GoogleProfile(
        String issuer,
        String subject,
        String email,
        boolean emailVerified,
        String fullName,
        String pictureUrl
    ) {
    }

    /**
     * @return id của User được phép tạo phiên
     * @throws OAuth2LoginRejectedException khi không được tạo phiên
     */
    @Transactional
    public UUID resolveUser(GoogleProfile profile) {
        Optional<OAuthIdentity> identity = identities.findByProviderAndIssuerAndSubject(
            OAuthIdentity.PROVIDER_GOOGLE,
            profile.issuer(),
            profile.subject()
        );

        if (identity.isPresent()) {
            // Email Google có đổi cũng không ghi đè email local.
            User user = users.findById(identity.get().getUserId())
                .orElseThrow(() -> new OAuth2LoginRejectedException("OAUTH2_LOGIN_FAILED"));

            if (!user.isActive()) {
                throw new OAuth2LoginRejectedException("ACCOUNT_LOCKED");
            }

            return user.getId();
        }

        if (profile.email() == null || profile.email().isBlank() || !profile.emailVerified()) {
            throw new OAuth2LoginRejectedException("OAUTH2_EMAIL_NOT_VERIFIED");
        }

        // Email trùng tài khoản đã có: không tự nối, kể cả tài khoản chưa xác thực.
        if (users.findByEmail(profile.email()).isPresent()) {
            throw new OAuth2LoginRejectedException("OAUTH2_ACCOUNT_LINK_REQUIRED");
        }

        String fullName = profile.fullName() == null || profile.fullName().isBlank()
            ? profile.email()
            : profile.fullName();

        User user = users.createGoogleMember(
            truncate(fullName, 100),
            profile.email(),
            profile.pictureUrl() != null && profile.pictureUrl().length() <= 1024
                ? profile.pictureUrl()
                : null
        );

        identities.save(new OAuthIdentity(
            user.getId(),
            OAuthIdentity.PROVIDER_GOOGLE,
            profile.issuer(),
            profile.subject(),
            profile.email(),
            clock.instant()
        ));

        return user.getId();
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
