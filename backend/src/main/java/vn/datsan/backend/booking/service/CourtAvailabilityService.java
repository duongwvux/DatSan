package vn.datsan.backend.booking.service;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.datsan.backend.booking.dto.CourtAvailability;
import vn.datsan.backend.booking.dto.CourtAvailability.Slot;
import vn.datsan.backend.booking.dto.CourtAvailability.Status;
import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.repository.BookingRepository;
import vn.datsan.backend.common.exception.ResourceNotFoundException;
import vn.datsan.backend.venue.repository.CourtScheduleRepository;
import vn.datsan.backend.venue.repository.CourtScheduleRepository.Block;
import vn.datsan.backend.venue.repository.CourtScheduleRepository.Hours;

@Service
@RequiredArgsConstructor
public class CourtAvailabilityService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Duration SLOT = Duration.ofMinutes(30);

    private final CourtScheduleRepository schedule;
    private final BookingRepository bookings;
    private final BookingHoldExpiry expiry;
    private final Clock clock;

    @Transactional
    public CourtAvailability forDate(UUID courtId, LocalDate date) {
        Hours hours = schedule.hoursForDay(courtId, date.getDayOfWeek().getValue())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sân con."));
        // The frontend grid starts at 05:00. Include earlier hours if the court opens before then.
        int firstHour = hours.open() ? Math.min(5, hours.opensAt().getHour()) : 5;
        Instant first = date.atTime(firstHour, 0).atZone(ZONE).toInstant();
        Instant midnight = date.plusDays(1).atStartOfDay(ZONE).toInstant();
        if (hours.open()) {
            expiry.refreshCourt(courtId, null, clock.instant());
        }
        List<Block> blocks = hours.open() ? schedule.overlappingBlocks(courtId, first, midnight) : List.of();
        List<Booking> occupied = hours.open() ? bookings.findOccupyingBookings(courtId, first, midnight) : List.of();
        List<Slot> slots = new ArrayList<>();
        Instant opens = hours.open() ? date.atTime(hours.opensAt()).atZone(ZONE).toInstant() : midnight;
        Instant closes = hours.open() ? date.atTime(hours.closesAt()).atZone(ZONE).toInstant() : midnight;
        for (Instant start = first; start.isBefore(midnight); start = start.plus(SLOT)) {
            Instant end = start.plus(SLOT);
            Status status = start.isBefore(opens) || end.isAfter(closes)
                    ? Status.CLOSED : occupancy(start, end, blocks, occupied);
            slots.add(new Slot(start, end, status));
        }
        return new CourtAvailability(courtId, date, (int) SLOT.toMinutes(), slots);
    }

    private Status occupancy(Instant start, Instant end, List<Block> blocks, List<Booking> occupied) {
        for (Block block : blocks) {
            if (block.startsAt().isBefore(end) && block.endsAt().isAfter(start)) {
                return Status.BLOCKED;
            }
        }
        Status status = Status.AVAILABLE;
        for (Booking booking : occupied) {
            if (booking.getStartsAt().isBefore(end) && booking.getEndsAt().isAfter(start)) {
                if (booking.getStatus() == BookingStatus.PAID || booking.getStatus() == BookingStatus.CONFIRMED) {
                    return Status.BOOKED;
                }
                status = Status.HELD;
            }
        }
        return status;
    }
}
