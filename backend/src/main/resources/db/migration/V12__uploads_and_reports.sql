-- TV5: tải tệp (POST /uploads) và báo cáo/khiếu nại (UC-09, UC-20 phần báo cáo).
-- Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test).

-- Mục đích tệp quyết định loại tệp được nhận và tệp công khai hay riêng tư.
-- Để trống được: tệp tạo trước V12 không có mục đích.
ALTER TABLE files ADD COLUMN purpose VARCHAR(30);
ALTER TABLE files ADD CONSTRAINT ck_files_purpose CHECK (purpose IN (
    'AVATAR', 'VENUE_IMAGE', 'REVIEW_IMAGE', 'ANNOUNCEMENT_IMAGE',
    'OWNER_DOCUMENT', 'REFUND_PROOF', 'REPORT_EVIDENCE'
));

-- Khóa truy cập ngẫu nhiên của tệp riêng tư; null với tệp công khai.
ALTER TABLE files ADD COLUMN access_key VARCHAR(64);

CREATE TABLE reports (
    id                  UUID PRIMARY KEY,
    reporter_account_id UUID                     NOT NULL REFERENCES users (id),
    booking_id          UUID                     REFERENCES bookings (id),
    venue_id            UUID                     REFERENCES venues (id),
    title               VARCHAR(255)             NOT NULL,
    description         TEXT                     NOT NULL,
    status              VARCHAR(30)              NOT NULL,
    handled_by_admin_id UUID                     REFERENCES users (id),
    resolution_note     TEXT,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    resolved_at         TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_reports_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT ck_reports_resolution CHECK (
        (status = 'OPEN' AND resolved_at IS NULL)
        OR (status = 'RESOLVED' AND resolved_at IS NOT NULL AND resolution_note IS NOT NULL)
    )
);

CREATE INDEX ix_reports_reporter_created ON reports (reporter_account_id, created_at);
CREATE INDEX ix_reports_status_created ON reports (status, created_at);

CREATE TABLE report_attachments (
    report_id     UUID    NOT NULL REFERENCES reports (id) ON DELETE CASCADE,
    file_id       UUID    NOT NULL REFERENCES files (id),
    display_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT pk_report_attachments PRIMARY KEY (report_id, file_id)
);

CREATE INDEX ix_users_phone ON users (phone);
