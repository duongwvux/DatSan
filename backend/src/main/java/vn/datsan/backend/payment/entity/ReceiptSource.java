package vn.datsan.backend.payment.entity;

public enum ReceiptSource {
    /** Thành viên thanh toán qua cổng (VNPAY). */
    GATEWAY_PAYMENT,
    /** Chủ sân tự khai báo, với đơn đặt hộ Guest. */
    OWNER_RECORDED
}
