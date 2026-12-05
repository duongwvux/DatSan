-- Mỗi đơn chỉ có một giao dịch thành công, kể cả khi hai webhook khác mã giao dịch đến cùng lúc.
CREATE UNIQUE INDEX uq_payment_transactions_one_success
    ON payment_transactions (booking_id) WHERE status = 'SUCCEEDED';

-- Đếm thông báo chưa đọc cho chuông.
CREATE INDEX ix_notifications_unread
    ON notifications (recipient_account_id) WHERE read_at IS NULL;
