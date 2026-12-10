package vn.datsan.backend.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /admin/reports/{id}/resolutions: kết luận hoặc biện pháp xử lý. */
public record ResolveReportRequest(
    @NotBlank @Size(max = 2000) String note
) {
}
