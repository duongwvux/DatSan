package vn.datsan.backend.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.UUID;

public final class OwnerBookingRequests {
    private OwnerBookingRequests() {}

    public enum Attendance { ATTENDED, ABSENT }
    public record Guest(@NotBlank @Size(max=150) String fullName, @NotNull @PastOrPresent LocalDate dateOfBirth,
                        @NotBlank @Size(max=25) String phone) {}
    public record CreateGuest(@NotNull UUID courtId, @NotNull Instant startAt, @NotNull Instant endAt,
                              @Size(max=60) String discountCode, @NotNull @Valid Guest guest,
                              @PositiveOrZero Long actualReceived, String note) {
        public CreateBookingRequest slot() {
            return new CreateBookingRequest(courtId, startAt, endAt, discountCode, note);
        }
    }
    public record RefundProof(@NotNull @Positive Long refundedAmount, @NotNull Instant refundedAt, UUID proofFileId) {}
    public record Cancel(@NotBlank String reason, @Valid RefundProof refund) {}
    public record Reason(@NotBlank String reason) {}
    public record Result(@NotNull Attendance attendance, @PositiveOrZero Long actualReceived) {}
    public record Receipt(@NotNull @PositiveOrZero Long actualReceived) {}
}
