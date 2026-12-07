package vn.datsan.backend.booking.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import vn.datsan.backend.booking.entity.Booking;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Query("""
        select b from Booking b
        where b.court.id = :courtId
          and b.status in (HOLD, PAYMENT_GRACE, PAID, CONFIRMED)
          and b.startsAt < :endsAt and b.endsAt > :startsAt
        order by b.startsAt
        """)
    List<Booking> findOccupyingBookings(UUID courtId, Instant startsAt, Instant endsAt);

    /** Khóa đơn (SELECT ... FOR UPDATE) để callback thanh toán, tác vụ nền và thao tác người dùng không chồng nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lockById(UUID id);
}
