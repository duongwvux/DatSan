package vn.datsan.backend.stats.dto;

import java.time.Instant;
import java.util.UUID;

public record CommissionLineResponse(
        UUID bookingId,
        String bookingCode,
        String bookingType,
        String status,
        Instant endAt,
        long actualReceived,
        long commission
) {
}
