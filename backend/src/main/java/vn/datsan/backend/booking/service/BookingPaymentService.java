package vn.datsan.backend.booking.service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.booking.entity.Booking;
import vn.datsan.backend.booking.entity.BookingStatus;
import vn.datsan.backend.booking.entity.BookingStatusEvent;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import vn.datsan.backend.booking.repository.BookingRepository;
import vn.datsan.backend.booking.repository.BookingSnapshotRepository;
import vn.datsan.backend.booking.repository.BookingStatusEventRepository;

/**
 * Hợp đồng của module booking cho module payment và notification (TV3), theo mục 10.1
 * {@code use-case-api.md}: payment gọi {@code markPaid}, hoàn tất hoàn tiền gọi {@code markRefunded}.
 * Mỗi bước chuyển cập nhật bookings.status, ghi booking_status_events và phát
 * {@link BookingStatusChanged} trong cùng transaction.
 */
@Service
@RequiredArgsConstructor
public class BookingPaymentService {
    public static final String REASON_PAYMENT_RECEIVED = "PAYMENT_RECEIVED";
    public static final String REASON_REFUND_COMPLETED = "REFUND_COMPLETED";

    private final BookingRepository bookings;
    private final BookingSnapshotRepository snapshots;
    private final BookingStatusEventRepository statusEvents;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public Optional<BookingSnapshot> find(UUID bookingId) {
        return snapshots.findById(bookingId);
    }

    /** Khóa đơn tới hết transaction rồi trả ảnh chụp mới nhất. */
    @Transactional
    public Optional<BookingSnapshot> lockForPayment(UUID bookingId) {
        return bookings.lockById(bookingId).flatMap(booking -> snapshots.findById(booking.getId()));
    }

    /** Tìm đơn theo mã đơn (đã viết hoa) xuất hiện trong nội dung chuyển khoản. */
    @Transactional(readOnly = true)
    public List<UUID> findIdsByBookingCodes(Collection<String> upperCodes) {
        return upperCodes.isEmpty() ? List.of() : bookings.findIdsByUpperBookingCodes(upperCodes);
    }

    /** T05/T08: HOLD/PAYMENT_GRACE → PAID, ghi paidAt và approvalDeadline. */
    @Transactional
    public BookingSnapshot markPaid(UUID bookingId, Instant paidAt) {
        Booking booking = bookings.lockById(bookingId).orElseThrow();
        BookingStatus from = booking.getStatus();

        booking.markPaid(paidAt);
        record(booking, from, REASON_PAYMENT_RECEIVED, null, paidAt);

        return snapshots.findById(bookingId).orElseThrow();
    }

    /** T20: CANCELLED → REFUNDED khi chủ sân và thành viên đều đã xác nhận hoàn tiền. */
    @Transactional
    public BookingSnapshot markRefunded(UUID bookingId, UUID actorAccountId, Instant at) {
        Booking booking = bookings.lockById(bookingId).orElseThrow();
        BookingStatus from = booking.getStatus();

        booking.markRefunded();
        record(booking, from, REASON_REFUND_COMPLETED, actorAccountId, at);

        return snapshots.findById(bookingId).orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<BookingSnapshot> findConfirmedMemberBookingsStartingBetween(Instant from, Instant to) {
        return snapshots.findConfirmedMemberBookingsStartingBetween(from, to);
    }

    @Transactional(readOnly = true)
    public List<BookingSnapshot> findConfirmedBookingsEndedBetween(Instant from, Instant to) {
        return snapshots.findConfirmedBookingsEndedBetween(from, to);
    }

    private void record(
            Booking booking,
            BookingStatus from,
            String reasonCode,
            UUID actorAccountId,
            Instant at
    ) {
        statusEvents.save(new BookingStatusEvent(
            booking.getId(), from, booking.getStatus(), reasonCode, null, actorAccountId, at));
        // Ghi xuống DB trước khi đọc lại bằng SQL trong cùng transaction.
        bookings.flush();
        events.publishEvent(new BookingStatusChanged(
            UUID.randomUUID(),
            booking.getId(),
            booking.getBookingCode(),
            booking.getBookingType(),
            booking.getCourt().getId(),
            booking.getMemberAccountId(),
            from,
            booking.getStatus(),
            reasonCode,
            actorAccountId,
            booking.getStartsAt(),
            booking.getEndsAt(),
            at
        ));
    }
}
