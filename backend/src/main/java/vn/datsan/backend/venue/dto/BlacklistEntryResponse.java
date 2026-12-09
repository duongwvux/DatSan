package vn.datsan.backend.venue.dto;

import java.time.Instant;
import java.util.UUID;

public record BlacklistEntryResponse(
        UUID id,
        MemberSummary member,
        String relatedBookingCode,
        long debtAmount,
        String reason,
        Instant createdAt,
        Instant removedAt
) {
    public record MemberSummary(String fullName, String accountCode) {
    }
}
