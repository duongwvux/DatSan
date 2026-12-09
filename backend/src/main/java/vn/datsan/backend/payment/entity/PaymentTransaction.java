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
 * Một giao dịch trừ tiền thành công do cổng thanh toán báo. Duy nhất theo
 * (provider, gatewayTransactionRef) và theo yêu cầu thanh toán, nên kết quả báo lặp không ghi hai lần.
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

    @Column(nullable = false)
    private UUID paymentRequestId;

    @Column(nullable = false)
    private UUID bookingId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentTransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private PaymentReviewReason reviewReason;

    @Column(length = 20)
    private String bankCode;

    /** Mã giao dịch phía ngân hàng, để đối chiếu khi cần. */
    @Column(length = 255)
    private String bankTransactionNo;

    private Instant gatewayOccurredAt;

    /** Thời điểm backend nhận kết quả hợp lệ; dùng để so với hạn đối soát (Q05). */
    @Column(nullable = false)
    private Instant receivedAt;

    /** Quản trị viên đã hoàn khoản REQUIRES_REVIEW này cho khách (V10). */
    private Instant refundedAt;

    private UUID refundedByAdminId;

    @Column(length = 500)
    private String refundNote;

    public PaymentTransaction(
            String provider,
            String gatewayTransactionRef,
            UUID paymentRequestId,
            UUID bookingId,
            BigDecimal amount,
            PaymentReviewReason reviewReason,
            String bankCode,
            String bankTransactionNo,
            Instant gatewayOccurredAt,
            Instant receivedAt
    ) {
        this.id = UUID.randomUUID();
        this.provider = Objects.requireNonNull(provider, "provider");
        this.gatewayTransactionRef = Objects.requireNonNull(gatewayTransactionRef, "gatewayTransactionRef");
        this.paymentRequestId = Objects.requireNonNull(paymentRequestId, "paymentRequestId");
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.status = reviewReason == null
            ? PaymentTransactionStatus.SUCCEEDED
            : PaymentTransactionStatus.REQUIRES_REVIEW;
        this.reviewReason = reviewReason;
        this.bankCode = truncate(bankCode, 20);
        this.bankTransactionNo = truncate(bankTransactionNo, 255);
        this.gatewayOccurredAt = gatewayOccurredAt;
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
    }

    public boolean isSucceeded() {
        return status == PaymentTransactionStatus.SUCCEEDED;
    }

    public boolean isRefunded() {
        return refundedAt != null;
    }

    /** Ghi nhận quản trị viên đã hoàn tiền; chỉ cho khoản REQUIRES_REVIEW chưa hoàn. */
    public void markRefunded(UUID adminId, String note, Instant at) {
        if (status != PaymentTransactionStatus.REQUIRES_REVIEW || refundedAt != null) {
            throw new IllegalStateException("Transaction " + id + " cannot be refunded");
        }
        this.refundedByAdminId = Objects.requireNonNull(adminId, "adminId");
        this.refundNote = Objects.requireNonNull(note, "note");
        this.refundedAt = Objects.requireNonNull(at, "at");
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
