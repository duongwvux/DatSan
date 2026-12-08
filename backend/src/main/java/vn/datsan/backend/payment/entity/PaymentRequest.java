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
 * Một lần thanh toán 100% hóa đơn qua cổng VNPAY cho đơn thành viên. Mỗi lần bấm thanh toán là một
 * yêu cầu với mã giao dịch ({@code vnp_TxnRef}) riêng, nên lần trước bị hủy thì thanh toán lại được.
 */
@Entity
@Table(name = "payment_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentRequest {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID bookingId;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(nullable = false, length = 100)
    private String txnRef;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amountDue;

    @Column(nullable = false)
    private String orderInfo;

    @Column(nullable = false, length = 2048)
    private String paymentUrl;

    @Column(nullable = false, length = 45)
    private String clientIp;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentRequestStatus status;

    @Column(length = 10)
    private String responseCode;

    private Instant completedAt;

    public PaymentRequest(
            UUID id,
            UUID bookingId,
            String provider,
            String txnRef,
            BigDecimal amountDue,
            String orderInfo,
            String paymentUrl,
            String clientIp,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.provider = Objects.requireNonNull(provider, "provider");
        this.txnRef = Objects.requireNonNull(txnRef, "txnRef");
        this.amountDue = Objects.requireNonNull(amountDue, "amountDue");
        this.orderInfo = Objects.requireNonNull(orderInfo, "orderInfo");
        this.paymentUrl = Objects.requireNonNull(paymentUrl, "paymentUrl");
        this.clientIp = Objects.requireNonNull(clientIp, "clientIp");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.status = PaymentRequestStatus.PENDING;
    }

    public boolean isPending() {
        return status == PaymentRequestStatus.PENDING;
    }

    public void succeed(String responseCode, Instant at) {
        complete(PaymentRequestStatus.SUCCEEDED, responseCode, at);
    }

    public void fail(String responseCode, Instant at) {
        complete(PaymentRequestStatus.FAILED, responseCode, at);
    }

    private void complete(PaymentRequestStatus result, String code, Instant at) {
        if (!isPending()) {
            throw new IllegalStateException("Payment request " + id + " is already " + status);
        }
        this.status = result;
        this.responseCode = code;
        this.completedAt = Objects.requireNonNull(at, "at");
    }
}
