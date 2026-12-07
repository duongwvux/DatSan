package vn.datsan.backend.payment.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import vn.datsan.backend.payment.entity.PaymentRequest;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, UUID> {

    /** Lần thanh toán gần nhất của đơn. */
    Optional<PaymentRequest> findFirstByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    /** Khóa yêu cầu để IPN và Return URL báo cùng lúc chỉ một bên ghi nhận kết quả. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PaymentRequest r where r.provider = :provider and r.txnRef = :txnRef")
    Optional<PaymentRequest> lockByTxnRef(String provider, String txnRef);
}
