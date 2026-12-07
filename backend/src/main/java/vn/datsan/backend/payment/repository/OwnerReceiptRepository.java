package vn.datsan.backend.payment.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import vn.datsan.backend.payment.entity.OwnerReceipt;
import vn.datsan.backend.payment.entity.ReceiptSource;

public interface OwnerReceiptRepository extends JpaRepository<OwnerReceipt, UUID> {

    @Query("""
        select coalesce(sum(r.amountReceived), 0) from OwnerReceipt r
        where r.bookingId = :bookingId and r.source = :source
        """)
    BigDecimal sumByBookingAndSource(UUID bookingId, ReceiptSource source);

    @Query("select coalesce(sum(r.amountReceived), 0) from OwnerReceipt r where r.bookingId = :bookingId")
    BigDecimal sumByBooking(UUID bookingId);

    List<OwnerReceipt> findByBookingIdOrderByReceivedAtAsc(UUID bookingId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from OwnerReceipt r where r.bookingId = :bookingId and r.source = :source")
    int deleteByBookingAndSource(UUID bookingId, ReceiptSource source);
}
