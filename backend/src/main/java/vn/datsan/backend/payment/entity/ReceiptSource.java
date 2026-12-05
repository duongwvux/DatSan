package vn.datsan.backend.payment.entity;

public enum ReceiptSource {
    /** Thành viên chuyển khoản, xác nhận qua cổng thanh toán. */
    GATEWAY_TRANSFER,
    /** Chủ sân tự khai báo, với đơn đặt hộ Guest. */
    OWNER_RECORDED
}
