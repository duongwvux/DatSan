package vn.datsan.backend.payment.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.payment.entity.PaymentTransaction;
import vn.datsan.backend.payment.entity.PaymentTransactionStatus;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    Optional<PaymentTransaction> findByProviderAndGatewayTransactionRef(String provider, String gatewayTransactionRef);

    boolean existsByBookingIdAndStatus(UUID bookingId, PaymentTransactionStatus status);

    List<PaymentTransaction> findByBookingIdOrderByReceivedAtAsc(UUID bookingId);
}
