package vn.datsan.backend.auth.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.auth.config.AuthProperties;
import vn.datsan.backend.auth.dto.RegisterRequest;
import vn.datsan.backend.auth.entity.OneTimeToken;
import vn.datsan.backend.auth.entity.PasswordCredential;
import vn.datsan.backend.auth.event.AuthMailRequested;
import vn.datsan.backend.auth.repository.PasswordCredentialRepository;
import vn.datsan.backend.common.exception.BusinessValidationException;
import vn.datsan.backend.common.exception.FieldErrorResponse;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.DateOfBirthPolicy;
import vn.datsan.backend.user.service.PhoneNormalizer;
import vn.datsan.backend.user.service.UserAccountService;

@Service
@RequiredArgsConstructor
public class RegistrationService {
    private static final String INVALID_TOKEN_CODE = "EMAIL_VERIFICATION_TOKEN_INVALID";

    private final UserAccountService users;
    private final PasswordCredentialRepository credentials;
    private final OneTimeTokenService oneTimeTokens;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final AuthProperties properties;
    private final Clock clock;

    /**
     * Tạo tài khoản MEMBER chưa xác thực email cùng credential và token xác thực.
     * Không cấp phiên; email được gửi sau khi commit.
     */
    @Transactional
    public void register(RegisterRequest request) {
        PasswordPolicy.validate(request.password(), "password");

        List<FieldErrorResponse> errors = new ArrayList<>();
        Optional<String> phone = PhoneNormalizer.normalize(request.phone());

        if (phone.isEmpty()) {
            errors.add(new FieldErrorResponse(
                "phone",
                "INVALID_FORMAT",
                "Số điện thoại không hợp lệ."
            ));
        }

        if (!DateOfBirthPolicy.isValid(request.dateOfBirth(), clock)) {
            errors.add(new FieldErrorResponse(
                "dateOfBirth",
                "INVALID_DATE",
                "Ngày sinh không hợp lệ (phải đủ %d tuổi).".formatted(DateOfBirthPolicy.MIN_AGE_YEARS)
            ));
        }

        if (!errors.isEmpty()) {
            throw new BusinessValidationException(errors);
        }

        User user = users.createLocalMember(
            request.fullName(),
            request.email(),
            phone.orElseThrow(),
            request.gender(),
            request.dateOfBirth(),
            request.contactAddress()
        );

        credentials.save(new PasswordCredential(
            user.getId(),
            passwordEncoder.encode(request.password()),
            clock.instant()
        ));

        sendVerification(user);
    }

    /** Gửi lại link. Luôn im lặng với email không tồn tại, đã xác thực hoặc còn cooldown. */
    @Transactional
    public void resendVerification(String email) {
        users.findByEmail(email)
            .filter(user -> user.isActive() && !user.isEmailVerified())
            .filter(user -> !oneTimeTokens.issuedWithin(
                user.getId(),
                OneTimeToken.Purpose.EMAIL_VERIFICATION,
                properties.resendCooldown()
            ))
            .ifPresent(this::sendVerification);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        OneTimeToken token = oneTimeTokens.consume(
            rawToken,
            OneTimeToken.Purpose.EMAIL_VERIFICATION,
            INVALID_TOKEN_CODE
        );

        // Token chỉ có giá trị với đúng email mà nó được gửi tới.
        User user = users.findById(token.getUserId())
            .filter(found -> found.getNormalizedEmail().equals(token.getTargetEmail()))
            .orElseThrow(() -> OneTimeTokenService.invalid(INVALID_TOKEN_CODE));

        users.markEmailVerified(user.getId());
    }

    private void sendVerification(User user) {
        String rawToken = oneTimeTokens.issue(
            user.getId(),
            OneTimeToken.Purpose.EMAIL_VERIFICATION,
            user.getNormalizedEmail(),
            properties.emailVerificationTtl()
        );

        events.publishEvent(new AuthMailRequested(
            AuthMailRequested.Type.EMAIL_VERIFICATION,
            user.getEmail(),
            rawToken
        ));
    }
}
