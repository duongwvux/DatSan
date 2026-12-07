package vn.datsan.backend.payment.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.payment.entity.PaymentRequest;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, UUID> {

    Optional<PaymentRequest> findByBookingId(UUID bookingId);

    List<PaymentRequest> findByCreatedAtAfter(Instant since);
}
