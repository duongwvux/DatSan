package vn.datsan.backend.payment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.entity.PaymentTransactionStatus;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    boolean existsByBookingIdAndStatus(UUID bookingId, PaymentTransactionStatus status);

    List<PaymentTransaction> findByBookingIdOrderByReceivedAtAsc(UUID bookingId);

    Optional<PaymentTransaction> findByPaymentRequestId(UUID paymentRequestId);

    /** Khóa giao dịch khi quản trị viên ghi nhận hoàn tiền, để hai lần bấm không cùng ghi. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PaymentTransaction t where t.id = :id")
    Optional<PaymentTransaction> lockById(@Param("id") UUID id);
}
