package vn.datsan.backend.payment.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import vn.datsan.backend.payment.entity.Refund;

public interface RefundRepository extends JpaRepository<Refund, UUID> {

    Optional<Refund> findByBookingId(UUID bookingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Refund r where r.id = :id")
    Optional<Refund> lockById(UUID id);

    /** A4: khoản hoàn chưa hoàn tất, chưa chuyển quản trị viên, đã tới hạn. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Refund r
        where r.status <> vn.datsan.backend.payment.entity.RefundStatus.COMPLETED
          and r.escalatedAt is null
          and r.dueAt <= :now
        order by r.dueAt
        """)
    List<Refund> lockOverdueForEscalation(Instant now);
}
