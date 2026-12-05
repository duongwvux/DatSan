package vn.datsan.backend.payment.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một giao dịch tiền vào do cổng thanh toán báo. Duy nhất theo (provider, gatewayTransactionRef)
 * nên webhook gửi lặp không ghi nhận hai lần.
 */
@Entity
@Table(name = "payment_transactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentTransaction {

    @Id
    private UUID id;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(nullable = false, length = 160)
    private String gatewayTransactionRef;

    private UUID paymentRequestId;

    private UUID bookingId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentTransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private PaymentReviewReason reviewReason;

    @Column(length = 40)
    private String accountNumber;

    @Column(length = 1000)
    private String transferContent;

    /** Mã tham chiếu phía ngân hàng, để đối chiếu khi cần. */
    @Column(length = 255)
    private String rawReference;

    private Instant gatewayOccurredAt;

    /** Thời điểm backend nhận webhook hợp lệ; dùng để so với hạn đối soát (Q05). */
    @Column(nullable = false)
    private Instant receivedAt;

    public PaymentTransaction(
            String provider,
            String gatewayTransactionRef,
            UUID paymentRequestId,
            UUID bookingId,
            BigDecimal amount,
            PaymentReviewReason reviewReason,
            String accountNumber,
            String transferContent,
            String rawReference,
            Instant gatewayOccurredAt,
            Instant receivedAt
    ) {
        this.id = UUID.randomUUID();
        this.provider = Objects.requireNonNull(provider, "provider");
        this.gatewayTransactionRef = Objects.requireNonNull(gatewayTransactionRef, "gatewayTransactionRef");
        this.paymentRequestId = paymentRequestId;
        this.bookingId = bookingId;
        this.amount = Objects.requireNonNull(amount, "amount");
        this.status = reviewReason == null
            ? PaymentTransactionStatus.SUCCEEDED
            : PaymentTransactionStatus.REQUIRES_REVIEW;
        this.reviewReason = reviewReason;
        this.accountNumber = truncate(accountNumber, 40);
        this.transferContent = truncate(transferContent, 1000);
        this.rawReference = truncate(rawReference, 255);
        this.gatewayOccurredAt = gatewayOccurredAt;
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");

        if (status == PaymentTransactionStatus.SUCCEEDED && bookingId == null) {
            throw new IllegalArgumentException("A succeeded transaction must belong to a booking");
        }
    }

    public boolean isSucceeded() {
        return status == PaymentTransactionStatus.SUCCEEDED;
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
