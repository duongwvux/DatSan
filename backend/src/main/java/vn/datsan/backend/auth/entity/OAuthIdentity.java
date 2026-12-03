package vn.datsan.backend.auth.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Getter
@Entity
@Table(
    name = "oauth_identities",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_oauth_identities_provider_issuer_subject",
            columnNames = {"provider", "issuer", "subject"}
        ),
        @UniqueConstraint(
            name = "uq_oauth_identities_user_provider",
            columnNames = {"user_id", "provider"}
        )
    }
)
public class OAuthIdentity {
    public static final String PROVIDER_GOOGLE = "GOOGLE";

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "provider", nullable = false, updatable = false, length = 30)
    private String provider;

    @Column(name = "issuer", nullable = false, updatable = false, length = 255)
    private String issuer;

    @Column(name = "subject", nullable = false, updatable = false, length = 255)
    private String subject;

    /** Email phía nhà cung cấp tại lúc liên kết; chỉ để tham khảo, không dùng làm định danh. */
    @Column(name = "provider_email", length = 254)
    private String providerEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OAuthIdentity() {
        // JPA
    }

    public OAuthIdentity(
            UUID userId,
            String provider,
            String issuer,
            String subject,
            String providerEmail,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId");
        this.provider = requireText(provider, "provider");
        this.issuer = requireText(issuer, "issuer");
        this.subject = requireText(subject, "subject");
        this.providerEmail = providerEmail;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }

        return value;
    }
}
