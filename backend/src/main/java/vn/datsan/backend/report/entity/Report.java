package vn.datsan.backend.report.entity;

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

/** Báo cáo/khiếu nại của thành viên hoặc chủ sân gửi quản trị viên (UC-09, UC-20 phần báo cáo). */
@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report {

    @Id
    private UUID id;

    @Column(name = "reporter_account_id", nullable = false, updatable = false)
    private UUID reporterAccountId;

    @Column(name = "booking_id", updatable = false)
    private UUID bookingId;

    @Column(name = "venue_id", updatable = false)
    private UUID venueId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReportStatus status;

    @Column(name = "handled_by_admin_id")
    private UUID handledByAdminId;

    @Column(name = "resolution_note", columnDefinition = "text")
    private String resolutionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "report_attachments", joinColumns = @JoinColumn(name = "report_id"))
    @OrderColumn(name = "display_order")
    @Column(name = "file_id", nullable = false)
    private List<UUID> attachmentFileIds = new ArrayList<>();

    public Report(
            UUID reporterAccountId,
            UUID bookingId,
            UUID venueId,
            String title,
            String description,
            List<UUID> attachmentFileIds,
            Instant now
    ) {
        this.id = UUID.randomUUID();
        this.reporterAccountId = Objects.requireNonNull(reporterAccountId);
        this.bookingId = bookingId;
        this.venueId = venueId;
        this.title = Objects.requireNonNull(title);
        this.description = Objects.requireNonNull(description);
        this.attachmentFileIds.addAll(attachmentFileIds);
        this.status = ReportStatus.OPEN;
        this.createdAt = Objects.requireNonNull(now);
    }

    public List<UUID> getAttachmentFileIds() {
        return Collections.unmodifiableList(attachmentFileIds);
    }

    public void resolve(UUID adminId, String note, Instant now) {
        if (status != ReportStatus.OPEN) {
            throw new IllegalStateException("Report " + id + " is already resolved");
        }
        this.status = ReportStatus.RESOLVED;
        this.handledByAdminId = Objects.requireNonNull(adminId);
        this.resolutionNote = Objects.requireNonNull(note);
        this.resolvedAt = Objects.requireNonNull(now);
    }
}
