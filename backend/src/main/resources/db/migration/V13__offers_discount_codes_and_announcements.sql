-- TV1: mã giảm giá và thông báo/khuyến mãi của chủ sân (UC-14), quản trị viên duyệt (UC-19).
-- Chỉ dùng cú pháp chạy được trên cả PostgreSQL và H2 (test).

-- discount_codes có từ V6 (PricingService đọc). Bổ sung thông tin duyệt và thời điểm tạo;
-- các dòng tạo trước V13 (dữ liệu test) nhận created_at mặc định.
ALTER TABLE discount_codes ADD COLUMN created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL;
ALTER TABLE discount_codes ADD COLUMN rejection_reason TEXT;
ALTER TABLE discount_codes ADD COLUMN reviewed_by_account_id UUID REFERENCES users (id);
ALTER TABLE discount_codes ADD COLUMN reviewed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE discount_codes ADD CONSTRAINT ck_discount_codes_status
    CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED'));

CREATE INDEX ix_discount_codes_venue_created ON discount_codes (venue_id, created_at);
CREATE INDEX ix_discount_codes_status_created ON discount_codes (approval_status, created_at);

-- BR-VEN-03: thông báo được duyệt hiển thị tối đa 3 tháng, tính từ lúc duyệt (visible_until).
CREATE TABLE announcements (
    id                     UUID PRIMARY KEY,
    venue_id               UUID                     NOT NULL REFERENCES venues (id),
    created_by_account_id  UUID                     NOT NULL REFERENCES users (id),
    title                  VARCHAR(255)             NOT NULL,
    body                   TEXT                     NOT NULL,
    approval_status        VARCHAR(30)              NOT NULL,
    rejection_reason       TEXT,
    reviewed_by_account_id UUID                     REFERENCES users (id),
    reviewed_at            TIMESTAMP WITH TIME ZONE,
    approved_at            TIMESTAMP WITH TIME ZONE,
    visible_until          TIMESTAMP WITH TIME ZONE,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_announcements_status CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_announcements_approved CHECK (
        (approval_status = 'APPROVED' AND approved_at IS NOT NULL AND visible_until IS NOT NULL)
        OR (approval_status <> 'APPROVED' AND approved_at IS NULL AND visible_until IS NULL)
    ),
    CONSTRAINT ck_announcements_rejected CHECK (
        approval_status <> 'REJECTED' OR rejection_reason IS NOT NULL
    )
);

CREATE INDEX ix_announcements_venue_created ON announcements (venue_id, created_at);
CREATE INDEX ix_announcements_status_created ON announcements (approval_status, created_at);
CREATE INDEX ix_announcements_public ON announcements (approval_status, visible_until);

CREATE TABLE announcement_images (
    announcement_id UUID    NOT NULL REFERENCES announcements (id) ON DELETE CASCADE,
    file_id         UUID    NOT NULL REFERENCES files (id),
    display_order   INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT pk_announcement_images PRIMARY KEY (announcement_id, file_id)
);
