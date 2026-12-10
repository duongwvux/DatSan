package vn.datsan.backend.report.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import vn.datsan.backend.report.entity.ReportStatus;

/**
 * Khớp {@code Report} ở frontend (entities/report). {@code reporter} chỉ có trong API quản trị.
 * URL tệp bằng chứng chỉ trả cho người gửi và quản trị viên.
 */
public record ReportResponse(
    UUID id,
    String title,
    String content,
    String relatedBookingCode,
    List<Attachment> attachments,
    ReportStatus status,
    Instant createdAt,
    Resolution resolution,
    Reporter reporter
) {
    public record Attachment(String fileName, String url) {
    }

    public record Resolution(String note, Instant resolvedAt) {
    }

    public record Reporter(String fullName, String accountCode) {
    }
}
