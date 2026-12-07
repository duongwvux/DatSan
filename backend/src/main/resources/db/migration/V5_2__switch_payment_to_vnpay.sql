-- Đổi thanh toán từ VietQR/SePay (V5) sang cổng VNPAY (TV3, 06/12/2026). V5 đã lên main nên không sửa,
-- mọi thay đổi nằm ở đây. Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test).
--
-- Dữ liệu SePay cũ (thông tin tài khoản nhận, nội dung chuyển khoản, giao dịch không khớp đơn) không
-- chuyển sang được mô hình VNPAY. Các lệnh thêm cột NOT NULL được đặt trước các lệnh xóa: nếu bảng đã có
-- dòng SePay thì migration dừng ở đó và PostgreSQL rollback toàn bộ, không mất gì. Khi đó cần xử lý tay
-- hoặc làm lại DB demo (docker compose down -v).

-- Mỗi lần thành viên bấm "Thanh toán qua VNPAY" là một yêu cầu, với mã giao dịch (vnp_TxnRef) riêng:
-- giao dịch bị hủy hay thất bại thì thanh toán lại bằng mã mới. Đơn chỉ PAID một lần (khóa đơn khi ghi nhận).
ALTER TABLE payment_requests ADD COLUMN provider VARCHAR(30) NOT NULL;
-- vnp_TxnRef: mã đơn + hậu tố ngẫu nhiên, chỉ gồm chữ hoa và số.
ALTER TABLE payment_requests ADD COLUMN txn_ref VARCHAR(100) NOT NULL;
ALTER TABLE payment_requests ADD COLUMN order_info VARCHAR(255) NOT NULL;
-- Link sang cổng VNPAY đã ký; chỉ trả cho người dùng khi yêu cầu còn chờ thanh toán.
ALTER TABLE payment_requests ADD COLUMN payment_url VARCHAR(2048) NOT NULL;
ALTER TABLE payment_requests ADD COLUMN client_ip VARCHAR(45) NOT NULL;
-- vnp_ExpireDate, bằng hạn giữ chỗ 5 phút của đơn.
ALTER TABLE payment_requests ADD COLUMN expires_at TIMESTAMP WITH TIME ZONE NOT NULL;
ALTER TABLE payment_requests ADD COLUMN status VARCHAR(20) NOT NULL;
-- vnp_ResponseCode của kết quả cổng trả về, ví dụ 00 thành công, 24 khách hủy.
ALTER TABLE payment_requests ADD COLUMN response_code VARCHAR(10);
ALTER TABLE payment_requests ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE;

-- Một đơn có thể có nhiều lần thanh toán; không còn nội dung chuyển khoản.
ALTER TABLE payment_requests DROP CONSTRAINT uq_payment_requests_booking;
ALTER TABLE payment_requests DROP CONSTRAINT uq_payment_requests_transfer_reference;
DROP INDEX ix_payment_requests_created;
ALTER TABLE payment_requests DROP COLUMN payout_account_id;
ALTER TABLE payment_requests DROP COLUMN bank_bin;
ALTER TABLE payment_requests DROP COLUMN bank_name;
ALTER TABLE payment_requests DROP COLUMN account_number;
ALTER TABLE payment_requests DROP COLUMN account_holder;
ALTER TABLE payment_requests DROP COLUMN transfer_reference;
ALTER TABLE payment_requests DROP COLUMN qr_payload;
ALTER TABLE payment_requests DROP COLUMN hold_deadline;
ALTER TABLE payment_requests DROP COLUMN grace_deadline;

ALTER TABLE payment_requests ADD CONSTRAINT uq_payment_requests_txn_ref UNIQUE (provider, txn_ref);
ALTER TABLE payment_requests ADD CONSTRAINT ck_payment_requests_status
    CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'));
CREATE INDEX ix_payment_requests_booking_created ON payment_requests (booking_id, created_at);

-- Giao dịch trừ tiền thành công do cổng báo về (IPN hoặc Return URL), duy nhất theo mã giao dịch của cổng
-- (vnp_TransactionNo) và theo lần thanh toán. Tiền về khi đơn đã hết hạn hoặc đã được thanh toán bằng giao
-- dịch khác thì lưu REQUIRES_REVIEW để hoàn. Không còn giao dịch "không khớp đơn" hay "thiếu/thừa tiền".
ALTER TABLE payment_transactions ALTER COLUMN payment_request_id SET NOT NULL;
ALTER TABLE payment_transactions ALTER COLUMN booking_id SET NOT NULL;
ALTER TABLE payment_transactions DROP CONSTRAINT ck_payment_transactions_reason;
ALTER TABLE payment_transactions ADD CONSTRAINT ck_payment_transactions_reason CHECK (
    (status = 'SUCCEEDED' AND review_reason IS NULL)
    OR (status = 'REQUIRES_REVIEW' AND review_reason IN ('LATE_PAYMENT', 'DUPLICATE_PAYMENT'))
);
ALTER TABLE payment_transactions ADD CONSTRAINT uq_payment_transactions_request UNIQUE (payment_request_id);
ALTER TABLE payment_transactions DROP COLUMN account_number;
ALTER TABLE payment_transactions DROP COLUMN transfer_content;
ALTER TABLE payment_transactions DROP COLUMN raw_reference;
ALTER TABLE payment_transactions ADD COLUMN bank_code VARCHAR(20);
ALTER TABLE payment_transactions ADD COLUMN bank_transaction_no VARCHAR(255);

-- Tiền chủ sân nhận qua cổng: GATEWAY_TRANSFER (chuyển khoản) đổi thành GATEWAY_PAYMENT.
ALTER TABLE owner_receipts DROP CONSTRAINT ck_owner_receipts_gateway;
ALTER TABLE owner_receipts DROP CONSTRAINT ck_owner_receipts_source;
UPDATE owner_receipts SET source = 'GATEWAY_PAYMENT' WHERE source = 'GATEWAY_TRANSFER';
ALTER TABLE owner_receipts ADD CONSTRAINT ck_owner_receipts_source
    CHECK (source IN ('GATEWAY_PAYMENT', 'OWNER_RECORDED'));
ALTER TABLE owner_receipts ADD CONSTRAINT ck_owner_receipts_gateway CHECK (
    (source = 'GATEWAY_PAYMENT' AND payment_transaction_id IS NOT NULL)
    OR (source = 'OWNER_RECORDED' AND payment_transaction_id IS NULL)
);
