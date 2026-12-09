-- Khoản khách đã trả qua VNPAY nhưng không làm đơn PAID (REQUIRES_REVIEW: trả sau hạn giữ chỗ hoặc trả
-- trùng) nằm ở tài khoản merchant của nền tảng, chủ sân không nhận. Quản trị viên hoàn lại cho khách ngoài
-- hệ thống rồi ghi nhận ở đây (TV3, Q04). Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2.
ALTER TABLE payment_transactions ADD COLUMN refunded_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE payment_transactions ADD COLUMN refunded_by_admin_id UUID;
-- Nội dung quản trị viên ghi lại, ví dụ mã giao dịch chuyển trả hoặc mã hoàn tiền trên cổng VNPAY.
ALTER TABLE payment_transactions ADD COLUMN refund_note VARCHAR(500);

ALTER TABLE payment_transactions ADD CONSTRAINT fk_payment_transactions_refunded_by
    FOREIGN KEY (refunded_by_admin_id) REFERENCES users (id);
ALTER TABLE payment_transactions ADD CONSTRAINT ck_payment_transactions_refund CHECK (
    (refunded_at IS NULL AND refunded_by_admin_id IS NULL AND refund_note IS NULL)
    OR (status = 'REQUIRES_REVIEW' AND refunded_at IS NOT NULL
        AND refunded_by_admin_id IS NOT NULL AND refund_note IS NOT NULL)
);

-- Danh sách khoản cần hoàn của quản trị viên.
CREATE INDEX ix_payment_transactions_review ON payment_transactions (status, refunded_at);
