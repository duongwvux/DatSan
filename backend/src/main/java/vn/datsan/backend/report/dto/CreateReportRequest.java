package vn.datsan.backend.report.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /reports (UC-09); nội dung tối đa 5000 ký tự, tối đa 5 tệp bằng chứng. */
public record CreateReportRequest(
    @NotBlank @Size(max = 255) String title,
    @NotBlank @Size(max = 5000) String content,
    UUID relatedBookingId,
    @Size(max = 5) List<@NotNull UUID> attachmentUploadIds
) {
}
