package vn.datsan.backend.auth.service;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import vn.datsan.backend.auth.entity.PasswordCredential;
import vn.datsan.backend.auth.repository.PasswordCredentialRepository;
import vn.datsan.backend.auth.service.SessionService.IssuedSession;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.service.EmailNormalizer;
import vn.datsan.backend.user.service.UserAccountService;

/**
 * Đăng nhập bằng email/mật khẩu. Cố ý không bọc trong một transaction: bộ đếm sai
 * phải được commit dù đăng nhập thất bại, và BCrypt không nên giữ kết nối DB.
 */
@Service
public class LoginService {
    private static final Logger audit = LoggerFactory.getLogger("AUDIT.auth");

    private final UserAccountService users;
    private final PasswordCredentialRepository credentials;
    private final LoginAttemptService attempts;
    private final SessionService sessions;
    private final PasswordEncoder passwordEncoder;

    /** Hash giả để email không tồn tại cũng tốn thời gian BCrypt như email thật. */
    private final String dummyHash;

    public LoginService(
            UserAccountService users,
            PasswordCredentialRepository credentials,
            LoginAttemptService attempts,
            SessionService sessions,
            PasswordEncoder passwordEncoder
    ) {
        this.users = users;
        this.credentials = credentials;
        this.attempts = attempts;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public IssuedSession login(String email, String password) {
        String normalizedEmail = EmailNormalizer.normalize(email);

        // Đang khóa thì từ chối ngay, không so mật khẩu và không kéo dài thời hạn khóa.
        Optional<Long> locked = attempts.secondsUntilUnlocked(normalizedEmail);

        if (locked.isPresent()) {
            throw temporarilyLocked(locked.get());
        }

        Optional<User> user = users.findByEmail(normalizedEmail);
        Optional<PasswordCredential> credential = user
            .flatMap(found -> credentials.findById(found.getId()));

        String hash = credential
            .map(PasswordCredential::getPasswordHash)
            .orElse(dummyHash);

        boolean passwordMatches = passwordEncoder.matches(password, hash)
            && credential.isPresent();

        if (!passwordMatches) {
            Optional<Long> lockedNow = recordFailure(normalizedEmail);

            if (lockedNow.isPresent()) {
                audit.warn("login_locked");
                throw temporarilyLocked(lockedNow.get());
            }

            throw invalidCredentials();
        }

        // Admin khóa: không tạo phiên, phản hồi trung tính để không lộ trạng thái.
        if (!user.get().isActive()) {
            throw invalidCredentials();
        }

        attempts.reset(normalizedEmail);

        IssuedSession session = sessions.create(user.get().getId());

        audit.info("login_success userId={} method=password", user.get().getId());

        return session;
    }

    private Optional<Long> recordFailure(String normalizedEmail) {
        try {
            return attempts.recordFailure(normalizedEmail);
        } catch (DataIntegrityViolationException ex) {
            // Hai lần sai đầu tiên đồng thời cùng tạo dòng: thử lại trên dòng đã có.
            return attempts.recordFailure(normalizedEmail);
        }
    }

    private static ApiException invalidCredentials() {
        return new ApiException(
            HttpStatus.UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Email hoặc mật khẩu không đúng."
        );
    }

    private static ApiException temporarilyLocked(long retryAfterSeconds) {
        return new ApiException(
            HttpStatus.TOO_MANY_REQUESTS,
            "LOGIN_TEMPORARILY_LOCKED",
            "Đăng nhập sai quá nhiều lần. Vui lòng thử lại sau.",
            retryAfterSeconds
        );
    }
}
