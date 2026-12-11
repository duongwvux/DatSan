package vn.datsan.backend.offer.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /admin/discount-codes/{id}/decisions và /admin/announcements/{id}/decisions (UC-19). */
public record ContentDecisionRequest(
    @NotNull Decision decision,
    @Size(max = 1000) String reason
) {
    public enum Decision {
        APPROVED,
        REJECTED
    }
}
