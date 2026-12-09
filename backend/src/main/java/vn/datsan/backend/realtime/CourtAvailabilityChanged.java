package vn.datsan.backend.realtime;

import java.time.Instant;
import java.util.UUID;

public record CourtAvailabilityChanged(UUID eventId, UUID courtId, Instant startAt, Instant endAt, boolean available) {
    public CourtAvailabilityChanged(UUID courtId, Instant startAt, Instant endAt, boolean available) {
        this(UUID.randomUUID(), courtId, startAt, endAt, available);
    }
}
