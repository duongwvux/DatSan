package vn.datsan.backend.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OwnerApplicationDecisionRequest(
        @NotNull(message = "Vui lòng chọn quyết định duyệt hoặc từ chối.")
        Decision decision,
        @Size(max = 500, message = "Lý do tối đa 500 ký tự.")
        String reason
) {
    public enum Decision {
        APPROVED,
        REJECTED
    }
}
