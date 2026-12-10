package vn.datsan.backend.user.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.common.exception.ApiException;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.user.entity.Gender;
import vn.datsan.backend.user.entity.Role;
import vn.datsan.backend.user.entity.User;
import vn.datsan.backend.user.entity.UserStatus;
import vn.datsan.backend.user.repository.UserRepository;

/**
 * Hợp đồng tài khoản mà module auth (và admin) dùng. Module user không phụ thuộc
 * ngược lại auth.
 */
@Service
@RequiredArgsConstructor
public class UserAccountService {
    private static final String EMAIL_CONSTRAINT = "uq_users_normalized_email";

    private final UserRepository users;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Optional<User> findById(UUID userId) {
        return users.findById(userId);
    }

    /** Tài khoản đang hoạt động có vai trò này, ví dụ để báo quản trị viên khoản hoàn quá hạn. */
    @Transactional(readOnly = true)
    public List<UUID> findActiveIdsByRole(Role role) {
        return users.findIdsByRoleAndStatus(role, UserStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return users.findByNormalizedEmail(EmailNormalizer.normalize(email));
    }

    @Transactional(readOnly = true)
    public Optional<User> findByAccountCode(String accountCode) {
        if (accountCode == null || accountCode.isBlank()) {
            return Optional.empty();
        }
        return users.findByAccountCode(accountCode.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public Page<User> search(String query, Pageable pageable) {
        String trimmed = query == null || query.isBlank() ? null : query.trim();
        return users.search(trimmed, pageable);
    }

    @Transactional
    public User grantRole(UUID userId, Role role) {
        User user = users.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        user.grantRole(role, clock.instant());
        return user;
    }

    @Transactional
    public User lockAccount(UUID userId, String reason) {
        User user = users.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        user.lock(reason, clock.instant());
        return user;
    }

    @Transactional
    public User unlockAccount(UUID userId) {
        User user = users.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        user.unlock(clock.instant());
        return user;
    }

    /**
     * Tạo tài khoản đăng ký bằng email: MEMBER, ACTIVE, chưa xác thực email.
     * Số điện thoại đã chuẩn hóa và ngày sinh đã kiểm tra ở tầng gọi.
     */
    @Transactional
    public User createLocalMember(
            String fullName,
            String email,
            String phone,
            Gender gender,
            LocalDate dateOfBirth,
            String contactAddress
    ) {
        return create(
            fullName,
            email,
            phone,
            null,
            false,
            Objects.requireNonNull(gender, "gender"),
            Objects.requireNonNull(dateOfBirth, "dateOfBirth"),
            contactAddress.trim()
        );
    }

    /** Tạo tài khoản từ Google với email đã được Google xác minh; chưa có giới tính, ngày sinh, địa chỉ. */
    @Transactional
    public User createGoogleMember(String fullName, String email, String avatarUrl) {
        return create(fullName, email, null, avatarUrl, true, null, null, null);
    }

    @Transactional
    public void markEmailVerified(UUID userId) {
        users.findById(userId)
            .ifPresent(user -> user.markEmailVerified(clock.instant()));
    }

    private User create(
            String fullName,
            String email,
            String phone,
            String avatarUrl,
            boolean emailVerified,
            Gender gender,
            LocalDate dateOfBirth,
            String contactAddress
    ) {
        String displayEmail = email.trim();
        String normalizedEmail = EmailNormalizer.normalize(email);

        if (users.existsByNormalizedEmail(normalizedEmail)) {
            throw emailAlreadyExists();
        }

        // Q03: số điện thoại là duy nhất. Kiểm tra ở tầng ứng dụng vì dữ liệu cũ có thể đã trùng.
        if (phone != null && users.existsByPhone(phone)) {
            throw phoneAlreadyExists();
        }

        Instant now = clock.instant();
        User user = new User(
            fullName.trim(),
            displayEmail,
            normalizedEmail,
            phone,
            now
        );
        user.assignAccountCode("TK" + user.getId().toString().replace("-", "")
            .substring(0, 8).toUpperCase(Locale.ROOT), now);

        if (avatarUrl != null) {
            user.changeAvatarUrl(avatarUrl, now);
        }

        if (gender != null || dateOfBirth != null || contactAddress != null) {
            user.changePersonalInfo(gender, dateOfBirth, contactAddress, now);
        }

        if (emailVerified) {
            user.markEmailVerified(now);
        }

        try {
            // Hai đăng ký đồng thời cùng email: UNIQUE ở DB quyết định.
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (isEmailConstraint(ex)) {
                throw emailAlreadyExists();
            }

            throw ex;
        }
    }

    private static boolean isEmailConstraint(DataIntegrityViolationException ex) {
        if (ex.getCause() instanceof ConstraintViolationException cause) {
            String name = cause.getConstraintName();

            return name != null
                && name.toLowerCase(Locale.ROOT).contains(EMAIL_CONSTRAINT);
        }

        return false;
    }

    public static ApiException phoneAlreadyExists() {
        return new ApiException(
            HttpStatus.CONFLICT,
            "PHONE_ALREADY_EXISTS",
            "Số điện thoại đã được sử dụng."
        );
    }

    private static ApiException emailAlreadyExists() {
        return new ApiException(
            HttpStatus.CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Email đã được sử dụng."
        );
    }
}
