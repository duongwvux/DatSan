package vn.datsan.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import vn.datsan.backend.auth.oauth2.GoogleLoginService;
import vn.datsan.backend.auth.oauth2.GoogleLoginService.GoogleProfile;
import vn.datsan.backend.auth.oauth2.OAuth2LoginRejectedException;
import vn.datsan.backend.auth.repository.PasswordCredentialRepository;
import vn.datsan.backend.user.entity.Gender;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.repository.UserRepository;
import vn.datsan.backend.user.service.UserAccountService;

@SpringBootTest
@ActiveProfiles("test")
@Import(AuthTestConfig.class)
class GoogleLoginServiceTest {
    private static final String ISSUER = "https://accounts.google.com";

    @Autowired GoogleLoginService googleLogin;
    @Autowired UserAccountService accounts;
    @Autowired UserRepository users;
    @Autowired PasswordCredentialRepository credentials;
    @Autowired TransactionTemplate transactions;

    @Test
    void newGoogleAccountBecomesVerifiedMemberWithoutPassword() {
        GoogleProfile profile = profile(newEmail(), true);

        UUID userId = googleLogin.resolveUser(profile);
        User user = users.findById(userId).orElseThrow();

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getRoles()).containsExactly(Role.MEMBER);
        assertThat(user.getPhone()).isNull();
        // Google không cung cấp các trường Q03; người dùng bổ sung sau ở trang hồ sơ.
        assertThat(user.getGender()).isNull();
        assertThat(user.getDateOfBirth()).isNull();
        assertThat(user.getContactAddress()).isNull();
        assertThat(credentials.existsById(userId)).isFalse();
    }

    @Test
    void returningGoogleAccountIsMatchedBySubjectNotEmail() {
        GoogleProfile profile = profile(newEmail(), true);
        UUID userId = googleLogin.resolveUser(profile);

        GoogleProfile emailChanged = new GoogleProfile(
            ISSUER, profile.subject(), newEmail(), true, "Ten Moi", null
        );

        assertThat(googleLogin.resolveUser(emailChanged)).isEqualTo(userId);
        // Email local không bị ghi đè.
        assertThat(users.findById(userId).orElseThrow().getNormalizedEmail())
            .isEqualTo(profile.email());
    }

    @Test
    void emailCollisionWithExistingAccountIsNotAutoLinked() {
        String email = newEmail();
        accounts.createLocalMember("Nguyen Van A", email, vn.datsan.backend.user.UserTestData.randomPhone(), Gender.MALE, LocalDate.of(2000, 1, 1), "Cầu Giấy, Hà Nội");

        assertThatThrownBy(() -> googleLogin.resolveUser(profile(email, true)))
            .isInstanceOf(OAuth2LoginRejectedException.class)
            .hasMessage("OAUTH2_ACCOUNT_LINK_REQUIRED");
    }

    @Test
    void unverifiedGoogleEmailIsRejected() {
        assertThatThrownBy(() -> googleLogin.resolveUser(profile(newEmail(), false)))
            .isInstanceOf(OAuth2LoginRejectedException.class)
            .hasMessage("OAUTH2_EMAIL_NOT_VERIFIED");
    }

    @Test
    void lockedAccountCannotLoginWithGoogle() {
        GoogleProfile profile = profile(newEmail(), true);
        UUID userId = googleLogin.resolveUser(profile);

        transactions.executeWithoutResult(tx ->
            users.findById(userId).orElseThrow().lock(java.time.Instant.now()));

        assertThatThrownBy(() -> googleLogin.resolveUser(profile))
            .isInstanceOf(OAuth2LoginRejectedException.class)
            .hasMessage("ACCOUNT_LOCKED");
    }

    private static GoogleProfile profile(String email, boolean verified) {
        return new GoogleProfile(
            ISSUER,
            "sub-" + UUID.randomUUID(),
            email,
            verified,
            "Nguyen Van A",
            "https://example.com/avatar.png"
        );
    }

    private static String newEmail() {
        return "google-" + UUID.randomUUID() + "@example.com";
    }
}
