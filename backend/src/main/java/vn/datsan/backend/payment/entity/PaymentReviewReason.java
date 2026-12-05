package vn.datsan.backend.payment.entity;

/** Lý do giao dịch cần xem lại (use-case-api.md mục 3.3). */
public enum PaymentReviewReason {
    /** Chuyển thiếu; không cộng dồn các lần chuyển. */
    UNDERPAID,
    /** Chuyển thừa; chỉ chấp nhận đúng 100% hóa đơn. */
    OVERPAID,
    /** Tiền đến khi đơn đã hết hạn đối soát, đã hủy hoặc đã hết hạn. */
    LATE_PAYMENT,
    /** Đơn đã được thanh toán bởi một giao dịch khác. */
    DUPLICATE_PAYMENT,
    /** Không tìm được đúng một đơn thành viên khớp nội dung chuyển khoản, hoặc sai tài khoản nhận. */
    UNMATCHED_BOOKING
}
