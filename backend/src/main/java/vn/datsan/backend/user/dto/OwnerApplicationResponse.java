package vn.datsan.backend.user.dto;

import java.time.Instant;
import java.util.UUID;

import vn.datsan.backend.admin.entity.OwnerApplication;
import vn.datsan.backend.admin.entity.OwnerApplicationStatus;

/** Hồ sơ của chính mình: không trả lại CCCD, số tài khoản, giấy tờ (use-case-api.md mục 7). */
public record OwnerApplicationResponse(
    UUID id,
    OwnerApplicationStatus status,
    String proposedVenueName,
    String proposedVenueAddress,
    String businessName,
    Instant submittedAt,
    Instant decidedAt,
    String rejectionReason
) {
    public static OwnerApplicationResponse from(OwnerApplication app) {
        return new OwnerApplicationResponse(
            app.getId(),
            app.getStatus(),
            app.getProposedVenueName(),
            app.getProposedVenueAddress(),
            app.getBusinessName(),
            app.getSubmittedAt(),
            app.getReviewedAt(),
            app.getRejectionReason()
        );
    }
}
