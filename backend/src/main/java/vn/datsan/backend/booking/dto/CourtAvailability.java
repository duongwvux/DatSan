package vn.datsan.backend.booking.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CourtAvailability(UUID courtId, LocalDate date, int slotMinutes, List<Slot> slots) {
    public record Slot(Instant startAt, Instant endAt, Status status) {}
    public enum Status { AVAILABLE, HELD, BOOKED, BLOCKED, CLOSED }
}
