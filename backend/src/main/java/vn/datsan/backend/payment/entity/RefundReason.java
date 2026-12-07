package vn.datsan.backend.payment.entity;

import java.time.Duration;

/** Nguyên nhân hoàn tiền và hạn hoàn tương ứng (Q06). */
public enum RefundReason {
    /** T13/T15: thành viên hủy đơn đã thanh toán, hạn 24 giờ. */
    MEMBER_CANCELLED(Duration.ofHours(24)),
    /** T12: chủ sân từ chối đơn PAID, hạn 12 giờ. */
    OWNER_REJECTED(Duration.ofHours(12)),
    /** T16 (và T23 với đơn đặt hộ Guest): chủ sân hủy, hạn 12 giờ. */
    OWNER_CANCELLED(Duration.ofHours(12)),
    /** T14: chủ sân không duyệt kịp hạn, hạn 12 giờ. */
    APPROVAL_TIMEOUT(Duration.ofHours(12));

    private final Duration refundWindow;

    RefundReason(Duration refundWindow) {
        this.refundWindow = refundWindow;
    }

    public Duration refundWindow() {
        return refundWindow;
    }
}
