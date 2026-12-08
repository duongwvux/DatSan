package vn.datsan.backend.payment.entity;

/** Lý do một giao dịch đã trừ tiền nhưng không chuyển đơn sang PAID; cần hoàn tiền cho khách. */
public enum PaymentReviewReason {
    /** Tiền về khi đơn đã hết hạn đối soát, đã hủy hoặc đã hết hạn (Q05). */
    LATE_PAYMENT,
    /** Đơn đã được thanh toán bởi một giao dịch khác (ví dụ thanh toán ở hai tab). */
    DUPLICATE_PAYMENT
}
