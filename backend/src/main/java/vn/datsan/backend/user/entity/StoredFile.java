package vn.datsan.backend.user.entity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "files")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoredFile {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 1000)
    private String storageKey;

    @Column(nullable = false, length = 255)
    private String originalName;

    @Column(nullable = false, length = 100)
    private String mimeType;

    private Long byteSize;

    private UUID uploadedByAccountId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public StoredFile(
            String storageKey,
            String originalName,
            String mimeType,
            Long byteSize,
            UUID uploadedByAccountId,
            Instant createdAt
    ) {
        this.id = UUID.randomUUID();
        this.storageKey = Objects.requireNonNull(storageKey);
        this.originalName = Objects.requireNonNull(originalName);
        this.mimeType = Objects.requireNonNull(mimeType);
        this.byteSize = byteSize;
        this.uploadedByAccountId = uploadedByAccountId;
        this.createdAt = Objects.requireNonNull(createdAt);
    }
}
