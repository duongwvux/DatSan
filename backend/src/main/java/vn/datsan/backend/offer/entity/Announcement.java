package vn.datsan.backend.offer.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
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
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Thông báo/khuyến mãi của địa điểm (UC-14); công khai từ lúc duyệt tới {@link #visibleUntil} (BR-VEN-03). */
@Entity
@Table(name = "announcements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Announcement {

    @Id
    private UUID id;

    @Column(name = "venue_id", nullable = false, updatable = false)
    private UUID venueId;

    @Column(name = "created_by_account_id", nullable = false, updatable = false)
    private UUID createdByAccountId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    private ContentStatus status;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Column(name = "reviewed_by_account_id")
    private UUID reviewedByAccountId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "visible_until")
    private Instant visibleUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "announcement_images", joinColumns = @JoinColumn(name = "announcement_id"))
    @OrderColumn(name = "display_order")
    @Column(name = "file_id", nullable = false)
    private List<UUID> imageFileIds = new ArrayList<>();

    public Announcement(
            UUID venueId,
            UUID createdByAccountId,
            String title,
            String body,
            List<UUID> imageFileIds,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.venueId = Objects.requireNonNull(venueId);
        this.createdByAccountId = Objects.requireNonNull(createdByAccountId);
        this.title = Objects.requireNonNull(title);
        this.body = Objects.requireNonNull(body);
        this.imageFileIds.addAll(imageFileIds);
        this.status = ContentStatus.PENDING;
        this.createdAt = Objects.requireNonNull(now);
    }

    public List<UUID> getImageFileIds() {
        return Collections.unmodifiableList(imageFileIds);
    }

    public void approve(UUID adminId, Instant now, Instant visibleUntil) {
        requirePending();
        this.status = ContentStatus.APPROVED;
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
        this.approvedAt = now;
        this.visibleUntil = Objects.requireNonNull(visibleUntil);
    }

    public void reject(UUID adminId, String reason, Instant now) {
        requirePending();
        this.status = ContentStatus.REJECTED;
        this.rejectionReason = Objects.requireNonNull(reason);
        this.reviewedByAccountId = Objects.requireNonNull(adminId);
        this.reviewedAt = Objects.requireNonNull(now);
    }

    private void requirePending() {
        if (status != ContentStatus.PENDING) {
            throw new IllegalStateException("Announcement " + id + " is already decided");
        }
    }
}
