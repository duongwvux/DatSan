package vn.datsan.backend.user.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_code", length = 40)
    private String accountCode;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    /** Email như người dùng nhập (đã trim), dùng để hiển thị và gửi thư. */
    @Column(name = "email", nullable = false, length = 254)
    private String email;

    /** Email đã chuẩn hóa, là khóa duy nhất để tra cứu. */
    @Column(name = "normalized_email", nullable = false, length = 254)
    private String normalizedEmail;

    /** Null với tài khoản tạo từ Google cho đến khi người dùng bổ sung. */
    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "avatar_url", length = 1024)
    private String avatarUrl;

    /** Ba trường hồ sơ theo Q03: bắt buộc khi đăng ký bằng email, null với tài khoản Google chưa bổ sung. */
    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 30)
    private Gender gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "contact_address", length = 255)
    private String contactAddress;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "lock_reason", length = 500)
    private String lockReason;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Set<Role> roles = EnumSet.noneOf(Role.class);

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
        // JPA
    }

    /** Tài khoản mới luôn ACTIVE và chỉ có vai trò MEMBER. */
    public User(
            String fullName,
            String email,
            String normalizedEmail,
            String phone,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.fullName = requireText(fullName, "fullName");
        this.email = requireText(email, "email");
        this.normalizedEmail = requireText(normalizedEmail, "normalizedEmail");
        this.phone = phone;
        this.status = UserStatus.ACTIVE;
        this.roles.add(Role.MEMBER);
        this.createdAt = Objects.requireNonNull(now, "now");
        this.updatedAt = now;
    }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public void markEmailVerified(Instant now) {
        Objects.requireNonNull(now, "now");

        if (emailVerifiedAt == null) {
            this.emailVerifiedAt = now;
            this.updatedAt = now;
        }
    }

    public void changeAvatarUrl(String avatarUrl, Instant now) {
        this.avatarUrl = avatarUrl;
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    /** Ghi giới tính, ngày sinh, địa chỉ liên hệ; kiểm tra giá trị nằm ở tầng gọi. */
    public void changePersonalInfo(
            Gender gender,
            LocalDate dateOfBirth,
            String contactAddress,
            Instant now
    ) {
        this.gender = gender;
        this.dateOfBirth = dateOfBirth;
        this.contactAddress = contactAddress;
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    /** Họ tên và số điện thoại (đã chuẩn hóa) khi người dùng sửa hồ sơ; kiểm tra ở tầng gọi. */
    public void changeContact(String fullName, String phone, Instant now) {
        this.fullName = requireText(fullName, "fullName");
        this.phone = phone;
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    /** Thêm vai trò, giữ nguyên các vai trò đang có (duyệt OWNER vẫn giữ MEMBER). */
    public void grantRole(Role role, Instant now) {
        if (roles.add(Objects.requireNonNull(role, "role"))) {
            this.updatedAt = Objects.requireNonNull(now, "now");
        }
    }

    public void assignAccountCode(String accountCode, Instant now) {
        this.accountCode = requireText(accountCode, "accountCode");
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    public void lock(Instant now) {
        lock(null, now);
    }

    public void lock(String reason, Instant now) {
        this.status = UserStatus.LOCKED;
        this.lockReason = reason;
        this.lockedAt = Objects.requireNonNull(now, "now");
        this.updatedAt = this.lockedAt;
    }

    public void unlock(Instant now) {
        this.status = UserStatus.ACTIVE;
        this.lockReason = null;
        this.lockedAt = null;
        this.updatedAt = Objects.requireNonNull(now, "now");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }

        return value;
    }
}
