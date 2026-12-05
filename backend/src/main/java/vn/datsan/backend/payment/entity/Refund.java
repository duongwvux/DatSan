package vn.datsan.backend.payment.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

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
 * Nghĩa vụ hoàn tiền của một đơn (BR-REF, Q06). Hoàn tiền nằm ngoài hệ thống: chủ sân tự chuyển
 * khoản rồi xác nhận, thành viên xác nhận đã nhận. Quá {@code dueAt} thì chuyển quản trị viên.
 */
@Entity
@Table(name = "refunds")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Refund {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_code", nullable = false, length = 50)
    private RefundReason reason;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amountDue;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amountRefunded;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RefundStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Null với khoản hoàn đơn đặt hộ Guest (đã hoàn xong lúc tạo). */
    private Instant dueAt;

    /** Thời điểm chủ sân khai báo đã chuyển tiền trả. */
    private Instant fundsReturnedAt;

    @Column(length = 120)
    private String transferReference;

    @Column(length = 500)
    private String ownerNote;

    private Instant ownerConfirmedAt;

    private UUID ownerConfirmationKey;

    private Instant memberConfirmedAt;

    private UUID proofFileId;

    private Instant escalatedAt;

    private UUID handledByAdminId;

    private Instant adminResolvedAt;

    @Column(length = 2000)
    private String resolutionNote;

    /** Danh sách {@link ContactedParty} cách nhau bởi dấu phẩy. */
    @Column(length = 50)
    private String resolutionContactedParties;

    /** Khoản hoàn 100% cho đơn thành viên đã thanh toán; hạn theo lý do (24h hoặc 12h). */
    public static Refund openForMember(UUID bookingId, RefundReason reason, BigDecimal amountDue, Instant now) {
        Refund refund = new Refund();
        refund.id = UUID.randomUUID();
        refund.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        refund.reason = Objects.requireNonNull(reason, "reason");
        refund.amountDue = requirePositive(amountDue);
        refund.amountRefunded = BigDecimal.ZERO;
        refund.status = RefundStatus.PENDING;
        refund.createdAt = Objects.requireNonNull(now, "now");
        refund.dueAt = now.plus(reason.refundWindow());
        return refund;
    }

    /** T23 + Q14: chủ sân hủy đơn đặt hộ Guest đã thu tiền và đã hoàn xong trước khi hủy. */
    public static Refund completedForGuest(
            UUID bookingId,
            BigDecimal refundedAmount,
            Instant refundedAt,
            UUID proofFileId,
            Instant now
    ) {
        Refund refund = new Refund();
        refund.id = UUID.randomUUID();
        refund.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        refund.reason = RefundReason.OWNER_CANCELLED;
        refund.amountDue = requirePositive(refundedAmount);
        refund.amountRefunded = refundedAmount;
        refund.status = RefundStatus.COMPLETED;
        refund.createdAt = Objects.requireNonNull(now, "now");
        refund.fundsReturnedAt = Objects.requireNonNull(refundedAt, "refundedAt");
        refund.ownerConfirmedAt = now;
        refund.proofFileId = proofFileId;
        return refund;
    }

    /** Chủ sân xác nhận đã chuyển trả: PENDING → OWNER_CONFIRMED. Bên gọi đã kiểm tra số tiền. */
    public void confirmByOwner(
            BigDecimal refundedAmount,
            Instant refundedAt,
            String transferReference,
            UUID proofFileId,
            String note,
            UUID idempotencyKey,
            Instant now
    ) {
        requireStatus(RefundStatus.PENDING);
        this.status = RefundStatus.OWNER_CONFIRMED;
        this.amountRefunded = refundedAmount;
        this.fundsReturnedAt = refundedAt;
        this.transferReference = transferReference;
        this.proofFileId = proofFileId;
        this.ownerNote = note;
        this.ownerConfirmationKey = idempotencyKey;
        this.ownerConfirmedAt = now;
    }

    /** Thành viên xác nhận đã nhận tiền: OWNER_CONFIRMED → COMPLETED. */
    public void confirmByMember(Instant now) {
        requireStatus(RefundStatus.OWNER_CONFIRMED);
        this.status = RefundStatus.COMPLETED;
        this.memberConfirmedAt = now;
    }

    /** A4: quá hạn mà chưa hoàn tất thì chuyển quản trị viên, chỉ một lần. */
    public boolean escalate(Instant now) {
        if (status == RefundStatus.COMPLETED || escalatedAt != null || dueAt == null || now.isBefore(dueAt)) {
            return false;
        }
        this.escalatedAt = now;
        return true;
    }

    /** Quản trị viên ghi kết quả xử lý; không đổi trạng thái hoàn tiền hay trạng thái đơn. */
    public void recordResolution(UUID adminId, String note, Collection<ContactedParty> contacted, Instant now) {
        if (escalatedAt == null) {
            throw new IllegalStateException("Refund " + id + " is not escalated");
        }
        this.handledByAdminId = Objects.requireNonNull(adminId, "adminId");
        this.resolutionNote = Objects.requireNonNull(note, "note");
        this.resolutionContactedParties = contacted.stream()
            .distinct()
            .sorted()
            .map(Enum::name)
            .collect(Collectors.joining(","));
        this.adminResolvedAt = now;
    }

    public List<ContactedParty> contactedParties() {
        if (resolutionContactedParties == null || resolutionContactedParties.isBlank()) {
            return List.of();
        }
        return Arrays.stream(resolutionContactedParties.split(","))
            .map(ContactedParty::valueOf)
            .toList();
    }

    private void requireStatus(RefundStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Refund " + id + " is " + status + ", expected " + expected);
        }
    }

    private static BigDecimal requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive");
        }
        return amount;
    }
}
