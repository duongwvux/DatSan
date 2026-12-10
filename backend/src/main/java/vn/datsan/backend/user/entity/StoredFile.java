package vn.datsan.backend.user.entity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Metadata của một tệp đã tải lên. Nội dung tệp nằm ở thư mục lưu trữ, tên tệp là {@link #id}.
 *
 * <p>{@link #storageKey} là đường dẫn tải về, các module khác dùng thẳng làm URL:
 * {@code /api/v1/uploads/{id}} với tệp công khai, thêm {@code ?key=...} với tệp riêng tư.
 * Chỉ API trả cho người có quyền xem (chủ tệp, quản trị viên) mới được đưa đường dẫn này ra ngoài.
 */
@Entity
@Table(name = "files")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoredFile {
    public static final String DOWNLOAD_PATH = "/api/v1/uploads/";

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

    /** Null với tệp tạo trước V12. */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private FilePurpose purpose;

    /** Khóa truy cập của tệp riêng tư; null với tệp công khai. */
    @Column(length = 64)
    private String accessKey;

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

    /** Tệp do người dùng tải lên; {@code accessKey} bắt buộc với mục đích riêng tư. */
    public static StoredFile upload(
            UUID id,
            FilePurpose purpose,
            String accessKey,
            String originalName,
            String mimeType,
            long byteSize,
            UUID uploadedByAccountId,
            Instant createdAt
    ) {
        Objects.requireNonNull(purpose, "purpose");
        if (purpose.isPrivate() == (accessKey == null)) {
            throw new IllegalArgumentException("accessKey is required only for private files");
        }

        String path = DOWNLOAD_PATH + id;
        StoredFile file = new StoredFile(
            accessKey == null ? path : path + "?key=" + accessKey,
            originalName,
            mimeType,
            byteSize,
            Objects.requireNonNull(uploadedByAccountId, "uploadedByAccountId"),
            createdAt
        );
        file.id = Objects.requireNonNull(id, "id");
        file.purpose = purpose;
        file.accessKey = accessKey;
        return file;
    }

    public boolean isPrivate() {
        // Tệp cũ không rõ mục đích được coi là riêng tư.
        return purpose == null || purpose.isPrivate();
    }

    public boolean isOwnedBy(UUID accountId) {
        return uploadedByAccountId != null && uploadedByAccountId.equals(accountId);
    }

    /** URL công khai, null với tệp riêng tư. */
    public String publicUrl() {
        return isPrivate() ? null : storageKey;
    }
}
