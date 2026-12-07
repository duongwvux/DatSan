package vn.datsan.backend.booking.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.booking.entity.BookingStatusEvent;

public interface BookingStatusEventRepository extends JpaRepository<BookingStatusEvent, UUID> {

    List<BookingStatusEvent> findByBookingIdOrderByChangedAtAsc(UUID bookingId);
}
