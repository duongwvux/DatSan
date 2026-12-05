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

/** Tiền chủ sân thực nhận của một đơn, cơ sở tính hoa hồng; độc lập với tổng hóa đơn. */
@Entity
@Table(name = "owner_receipts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OwnerReceipt {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID bookingId;

    private UUID paymentTransactionId;

    private UUID recordedByAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReceiptSource source;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amountReceived;

    @Column(nullable = false)
    private Instant receivedAt;

    @Column(length = 500)
    private String note;

    private OwnerReceipt(
            UUID bookingId,
            UUID paymentTransactionId,
            UUID recordedByAccountId,
            ReceiptSource source,
            BigDecimal amountReceived,
            Instant receivedAt,
            String note
    ) {
        this.id = UUID.randomUUID();
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.paymentTransactionId = paymentTransactionId;
        this.recordedByAccountId = recordedByAccountId;
        this.source = Objects.requireNonNull(source, "source");
        this.amountReceived = Objects.requireNonNull(amountReceived, "amountReceived");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        this.note = note;
    }

    /** Sinh tự động từ giao dịch chuyển khoản thành công của thành viên. */
    public static OwnerReceipt fromGateway(PaymentTransaction transaction) {
        if (!transaction.isSucceeded()) {
            throw new IllegalArgumentException("Only succeeded transactions create receipts");
        }
        return new OwnerReceipt(
            transaction.getBookingId(),
            transaction.getId(),
            null,
            ReceiptSource.GATEWAY_TRANSFER,
            transaction.getAmount(),
            transaction.getReceivedAt(),
            null
        );
    }

    /** Chủ sân khai báo số tiền đã thu trực tiếp của Guest. */
    public static OwnerReceipt recordedByOwner(
            UUID bookingId,
            UUID ownerAccountId,
            BigDecimal amount,
            Instant receivedAt,
            String note
    ) {
        return new OwnerReceipt(
            bookingId, null, ownerAccountId, ReceiptSource.OWNER_RECORDED, amount, receivedAt, note);
    }
}
