package vn.datsan.backend.booking.dto;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBookingRequest(@NotNull UUID courtId, @NotNull Instant startAt,
        @NotNull Instant endAt, @Size(max = 60) String discountCode, String note) {}
