package vn.datsan.backend.payment.entity;

/** Kết quả đối soát một giao dịch, độc lập với trạng thái đơn. */
public enum PaymentTransactionStatus {
    /** Đúng mã đơn, đủ 100%, còn hạn: đơn đã chuyển PAID. */
    SUCCEEDED,
    /** Sai lệch: lưu lại để tra cứu, không đổi trạng thái đơn (Q04). */
    REQUIRES_REVIEW
}
