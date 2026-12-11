package vn.datsan.backend.admin.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "owner_application_documents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OwnerApplicationDocument {

    @Id
    private UUID id;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "file_id", nullable = false)
    private UUID fileId;

    @Column(name = "document_type", nullable = false, length = 50)
    private String documentType;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    public OwnerApplicationDocument(UUID applicationId, UUID fileId, String documentType, Instant uploadedAt) {
        this.id = UUID.randomUUID();
        this.applicationId = java.util.Objects.requireNonNull(applicationId);
        this.fileId = java.util.Objects.requireNonNull(fileId);
        this.documentType = java.util.Objects.requireNonNull(documentType);
        this.uploadedAt = java.util.Objects.requireNonNull(uploadedAt);
    }
}
