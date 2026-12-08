package vn.datsan.backend.payment.entity;

/** Kết quả đối soát một giao dịch, độc lập với trạng thái đơn. */
public enum PaymentTransactionStatus {
    /** Đủ 100%, còn hạn: đơn đã chuyển PAID. */
    SUCCEEDED,
    /** Đã trừ tiền nhưng không chuyển PAID: lưu lại để hoàn tiền, không đổi trạng thái đơn. */
    REQUIRES_REVIEW
}
