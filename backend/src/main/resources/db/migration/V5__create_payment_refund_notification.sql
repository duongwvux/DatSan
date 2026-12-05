-- Thanh toán, tiền thực nhận, hoàn tiền và thông báo (TV3). V5 nối tiếp V2–V4 của TV2.
-- Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test); phần riêng PostgreSQL ở db/vendor/postgresql.
-- Tiền lưu DECIMAL(18,2) theo ERD nhưng luôn là số nguyên VND.

CREATE TABLE payment_requests (
    id                 UUID PRIMARY KEY,
    booking_id         UUID                     NOT NULL,
    -- venue_payout_accounts.id khi TV4 có bảng đó; FK thêm ở migration của TV4.
    payout_account_id  UUID,
    -- Bản chụp tài khoản nhận lúc tạo: mã QR đã phát không đổi khi chủ sân sửa tài khoản.
    bank_bin           VARCHAR(10)              NOT NULL,
    bank_name          VARCHAR(100)             NOT NULL,
    account_number     VARCHAR(40)              NOT NULL,
    account_holder     VARCHAR(150)             NOT NULL,
    -- Nội dung chuyển khoản, bằng booking_code.
    transfer_reference VARCHAR(120)             NOT NULL,
    amount_due         DECIMAL(18, 2)           NOT NULL,
    qr_payload         VARCHAR(1000)            NOT NULL,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    hold_deadline      TIMESTAMP WITH TIME ZONE NOT NULL,
    grace_deadline     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_payment_requests_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT uq_payment_requests_booking UNIQUE (booking_id),
    CONSTRAINT uq_payment_requests_transfer_reference UNIQUE (transfer_reference),
    CONSTRAINT ck_payment_requests_amount CHECK (amount_due > 0)
);

CREATE INDEX ix_payment_requests_created ON payment_requests (created_at);

-- Mọi giao dịch tiền vào nhận qua webhook, kể cả giao dịch không khớp đơn (để tra cứu).
CREATE TABLE payment_transactions (
    id                      UUID PRIMARY KEY,
    provider                VARCHAR(30)              NOT NULL,
    gateway_transaction_ref VARCHAR(160)             NOT NULL,
    payment_request_id      UUID,
    booking_id              UUID,
    amount                  DECIMAL(18, 2)           NOT NULL,
    status                  VARCHAR(30)              NOT NULL,
    review_reason           VARCHAR(30),
    account_number          VARCHAR(40),
    transfer_content        VARCHAR(1000),
    raw_reference           VARCHAR(255),
    gateway_occurred_at     TIMESTAMP WITH TIME ZONE,
    received_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_payment_transactions_request
        FOREIGN KEY (payment_request_id) REFERENCES payment_requests (id),
    CONSTRAINT fk_payment_transactions_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT uq_payment_transactions_provider_ref UNIQUE (provider, gateway_transaction_ref),
    CONSTRAINT ck_payment_transactions_status CHECK (status IN ('SUCCEEDED', 'REQUIRES_REVIEW')),
    CONSTRAINT ck_payment_transactions_reason CHECK (
        (status = 'SUCCEEDED' AND review_reason IS NULL AND booking_id IS NOT NULL)
        OR (status = 'REQUIRES_REVIEW' AND review_reason IN (
            'UNDERPAID', 'OVERPAID', 'LATE_PAYMENT', 'DUPLICATE_PAYMENT', 'UNMATCHED_BOOKING'))
    )
);

CREATE INDEX ix_payment_transactions_booking ON payment_transactions (booking_id);

-- Tiền chủ sân thực nhận: cơ sở tính hoa hồng 30% (TV4 đọc bảng này).
CREATE TABLE owner_receipts (
    id                     UUID PRIMARY KEY,
    booking_id             UUID                     NOT NULL,
    payment_transaction_id UUID,
    recorded_by_account_id UUID,
    source                 VARCHAR(30)              NOT NULL,
    amount_received        DECIMAL(18, 2)           NOT NULL,
    received_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    note                   VARCHAR(500),
    CONSTRAINT fk_owner_receipts_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_owner_receipts_transaction
        FOREIGN KEY (payment_transaction_id) REFERENCES payment_transactions (id),
    CONSTRAINT fk_owner_receipts_recorded_by FOREIGN KEY (recorded_by_account_id) REFERENCES users (id),
    CONSTRAINT uq_owner_receipts_transaction UNIQUE (payment_transaction_id),
    CONSTRAINT ck_owner_receipts_source CHECK (source IN ('GATEWAY_TRANSFER', 'OWNER_RECORDED')),
    CONSTRAINT ck_owner_receipts_amount CHECK (amount_received >= 0),
    CONSTRAINT ck_owner_receipts_gateway CHECK (
        (source = 'GATEWAY_TRANSFER' AND payment_transaction_id IS NOT NULL)
        OR (source = 'OWNER_RECORDED' AND payment_transaction_id IS NULL)
    )
);

CREATE INDEX ix_owner_receipts_booking ON owner_receipts (booking_id);

-- Đơn thành viên: PENDING → OWNER_CONFIRMED → COMPLETED. Đơn đặt hộ Guest: tạo thẳng COMPLETED (Q14).
CREATE TABLE refunds (
    id                           UUID PRIMARY KEY,
    booking_id                   UUID                     NOT NULL,
    reason_code                  VARCHAR(50)              NOT NULL,
    amount_due                   DECIMAL(18, 2)           NOT NULL,
    amount_refunded              DECIMAL(18, 2)           NOT NULL DEFAULT 0,
    status                       VARCHAR(30)              NOT NULL,
    created_at                   TIMESTAMP WITH TIME ZONE NOT NULL,
    due_at                       TIMESTAMP WITH TIME ZONE,
    funds_returned_at            TIMESTAMP WITH TIME ZONE,
    transfer_reference           VARCHAR(120),
    owner_note                   VARCHAR(500),
    owner_confirmed_at           TIMESTAMP WITH TIME ZONE,
    -- Idempotency-Key của lần chủ sân xác nhận, để gửi lại cùng key nhận lại đúng kết quả.
    owner_confirmation_key       UUID,
    member_confirmed_at          TIMESTAMP WITH TIME ZONE,
    -- files.id khi TV5 có bảng tệp; FK thêm sau.
    proof_file_id                UUID,
    escalated_at                 TIMESTAMP WITH TIME ZONE,
    handled_by_admin_id          UUID,
    admin_resolved_at            TIMESTAMP WITH TIME ZONE,
    resolution_note              VARCHAR(2000),
    resolution_contacted_parties VARCHAR(50),
    CONSTRAINT fk_refunds_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_refunds_admin FOREIGN KEY (handled_by_admin_id) REFERENCES users (id),
    CONSTRAINT uq_refunds_booking UNIQUE (booking_id),
    CONSTRAINT ck_refunds_reason CHECK (reason_code IN (
        'MEMBER_CANCELLED', 'OWNER_REJECTED', 'OWNER_CANCELLED', 'APPROVAL_TIMEOUT')),
    CONSTRAINT ck_refunds_status CHECK (status IN ('PENDING', 'OWNER_CONFIRMED', 'COMPLETED')),
    CONSTRAINT ck_refunds_amounts CHECK (amount_due > 0 AND amount_refunded >= 0)
);

CREATE INDEX ix_refunds_status_due ON refunds (status, due_at);

CREATE TABLE notifications (
    id                   UUID PRIMARY KEY,
    recipient_account_id UUID                     NOT NULL,
    booking_id           UUID,
    notification_type    VARCHAR(40)              NOT NULL,
    title                VARCHAR(200)             NOT NULL,
    content              VARCHAR(2000)            NOT NULL,
    -- Đường dẫn trong ứng dụng để mở khi bấm, ví dụ /me/bookings/{id}.
    link                 VARCHAR(500),
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    read_at              TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_account_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_booking FOREIGN KEY (booking_id) REFERENCES bookings (id)
);

CREATE INDEX ix_notifications_recipient_created ON notifications (recipient_account_id, created_at);

-- Đánh dấu đã nhắc để tác vụ A5/A6 chạy lặp vẫn chỉ nhắc một lần.
CREATE TABLE booking_reminders (
    booking_id    UUID                     NOT NULL,
    reminder_type VARCHAR(30)              NOT NULL,
    sent_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_booking_reminders PRIMARY KEY (booking_id, reminder_type),
    CONSTRAINT fk_booking_reminders_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT ck_booking_reminders_type CHECK (reminder_type IN ('START_SOON', 'RESULT_PENDING'))
);
