package vn.datsan.backend.payment.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Yêu cầu chuyển khoản 100% cho một đơn thành viên; mỗi đơn tối đa một yêu cầu. */
@Entity
@Table(name = "payment_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentRequest {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID bookingId;

    private UUID payoutAccountId;

    @Column(nullable = false, length = 10)
    private String bankBin;

    @Column(nullable = false, length = 100)
    private String bankName;

    @Column(nullable = false, length = 40)
    private String accountNumber;

    @Column(nullable = false, length = 150)
    private String accountHolder;

    @Column(nullable = false, unique = true, length = 120)
    private String transferReference;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amountDue;

    /** URL ảnh VietQR đã dựng sẵn số tiền và nội dung chuyển khoản. */
    @Column(nullable = false, length = 1000)
    private String qrPayload;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant holdDeadline;

    @Column(nullable = false)
    private Instant graceDeadline;

    public PaymentRequest(
            UUID bookingId,
            UUID payoutAccountId,
            String bankBin,
            String bankName,
            String accountNumber,
            String accountHolder,
            String transferReference,
            BigDecimal amountDue,
            String qrPayload,
            Instant createdAt,
            Instant holdDeadline,
            Instant graceDeadline
    ) {
        this.id = UUID.randomUUID();
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.payoutAccountId = payoutAccountId;
        this.bankBin = Objects.requireNonNull(bankBin, "bankBin");
        this.bankName = Objects.requireNonNull(bankName, "bankName");
        this.accountNumber = Objects.requireNonNull(accountNumber, "accountNumber");
        this.accountHolder = Objects.requireNonNull(accountHolder, "accountHolder");
        this.transferReference = Objects.requireNonNull(transferReference, "transferReference");
        this.amountDue = Objects.requireNonNull(amountDue, "amountDue");
        this.qrPayload = Objects.requireNonNull(qrPayload, "qrPayload");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.holdDeadline = Objects.requireNonNull(holdDeadline, "holdDeadline");
        this.graceDeadline = Objects.requireNonNull(graceDeadline, "graceDeadline");
    }
}
