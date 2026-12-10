-- Nghiệp vụ chủ sân, bảng giá Q10, danh sách đen, hồ sơ chủ sân và sao kê hoa hồng (TV4).
-- Nối tiếp V6–V9 trên main (TV1, TV2, TV5). Tương thích cả PostgreSQL và H2 (test).

ALTER TABLE users ADD COLUMN account_code VARCHAR(40);
ALTER TABLE users ADD COLUMN lock_reason VARCHAR(500);
ALTER TABLE users ADD COLUMN locked_at TIMESTAMP WITH TIME ZONE;
CREATE UNIQUE INDEX uq_users_account_code ON users (account_code);

CREATE TABLE files (
    id                     UUID PRIMARY KEY,
    storage_key            VARCHAR(1000)            NOT NULL,
    original_name          VARCHAR(255)             NOT NULL,
    mime_type              VARCHAR(100)             NOT NULL,
    byte_size              BIGINT,
    uploaded_by_account_id UUID                     REFERENCES users (id),
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_files_storage_key UNIQUE (storage_key)
);

CREATE TABLE venue_payout_accounts (
    id                  UUID PRIMARY KEY,
    venue_id            UUID                     NOT NULL REFERENCES venues (id),
    bank_bin            VARCHAR(10)              NOT NULL,
    bank_name           VARCHAR(150)             NOT NULL,
    account_holder_name VARCHAR(180)             NOT NULL,
    account_number      VARCHAR(40)              NOT NULL,
    is_active           BOOLEAN                  NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX ix_venue_payout_accounts_venue ON venue_payout_accounts (venue_id, is_active);

CREATE TABLE amenities (
    id   UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    CONSTRAINT uq_amenities_name UNIQUE (name)
);

CREATE TABLE venue_amenities (
    venue_id      UUID    NOT NULL REFERENCES venues (id),
    amenity_id    UUID    NOT NULL REFERENCES amenities (id),
    display_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT pk_venue_amenities PRIMARY KEY (venue_id, amenity_id)
);

CREATE TABLE venue_media (
    venue_id      UUID    NOT NULL REFERENCES venues (id),
    file_id       UUID    NOT NULL REFERENCES files (id),
    display_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT pk_venue_media PRIMARY KEY (venue_id, file_id)
);

-- Bảng court_price_rules đã được TV2 tạo ở V6; bổ sung các cột cho Q10 (DEFAULT/WEEKDAY/HOLIDAY).
ALTER TABLE court_price_rules ADD COLUMN kind VARCHAR(20) NOT NULL DEFAULT 'DEFAULT';
ALTER TABLE court_price_rules ADD COLUMN holiday_date DATE;
ALTER TABLE court_price_rules ADD COLUMN start_minute INTEGER;
ALTER TABLE court_price_rules ADD COLUMN end_minute INTEGER;
ALTER TABLE court_price_rules ADD COLUMN price_per_hour DECIMAL(18, 2);
ALTER TABLE court_price_rules ADD COLUMN created_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE court_price_rules ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE court_price_rules ADD CONSTRAINT ck_court_price_rules_kind
    CHECK (kind IN ('DEFAULT', 'WEEKDAY', 'HOLIDAY'));

CREATE TABLE court_price_rule_days (
    rule_id UUID    NOT NULL REFERENCES court_price_rules (id) ON DELETE CASCADE,
    weekday INTEGER NOT NULL,
    CONSTRAINT pk_court_price_rule_days PRIMARY KEY (rule_id, weekday),
    CONSTRAINT ck_court_price_rule_days_weekday CHECK (weekday BETWEEN 1 AND 7)
);

-- Bảng blacklist_entries đã được TV2 tạo ở V6; bổ sung thông tin đơn liên quan và khoản nợ (UC-15).
ALTER TABLE blacklist_entries ADD COLUMN related_booking_id UUID REFERENCES bookings (id);
ALTER TABLE blacklist_entries ADD COLUMN related_booking_code VARCHAR(50);
ALTER TABLE blacklist_entries ADD COLUMN debt_amount DECIMAL(18, 2) NOT NULL DEFAULT 0;
ALTER TABLE blacklist_entries ADD CONSTRAINT ck_blacklist_entries_debt CHECK (debt_amount >= 0);

CREATE TABLE owner_applications (
    id                     UUID PRIMARY KEY,
    applicant_account_id   UUID                     NOT NULL REFERENCES users (id),
    date_of_birth          DATE                     NOT NULL,
    national_id            VARCHAR(40)              NOT NULL,
    national_id_issue_date DATE                     NOT NULL,
    permanent_address      TEXT                     NOT NULL,
    phone                  VARCHAR(25)              NOT NULL,
    business_name          VARCHAR(255)             NOT NULL,
    registered_address     TEXT                     NOT NULL,
    business_sector        VARCHAR(255)             NOT NULL,
    business_capital       DECIMAL(18, 2)           NOT NULL,
    employee_count         INTEGER                  NOT NULL,
    establishment_subject  VARCHAR(255)             NOT NULL,
    proposed_venue_name    VARCHAR(255)             NOT NULL,
    proposed_venue_address TEXT                     NOT NULL,
    proposed_area_m2       DECIMAL(12, 2)           NOT NULL,
    proposed_court_count   INTEGER                  NOT NULL,
    opening_hours          VARCHAR(255)             NOT NULL,
    facility_description   TEXT,
    bank_bin               VARCHAR(10)              NOT NULL DEFAULT '970422',
    bank_name              VARCHAR(150)             NOT NULL,
    bank_account_number    VARCHAR(40)              NOT NULL,
    bank_account_holder    VARCHAR(180)             NOT NULL,
    status                 VARCHAR(30)              NOT NULL,
    submitted_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    reviewed_by_account_id UUID                     REFERENCES users (id),
    reviewed_at            TIMESTAMP WITH TIME ZONE,
    rejection_reason       TEXT,
    CONSTRAINT ck_owner_applications_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX ix_owner_applications_status_submitted
    ON owner_applications (status, submitted_at);

CREATE TABLE owner_application_sports (
    application_id UUID NOT NULL REFERENCES owner_applications (id) ON DELETE CASCADE,
    sport_id       UUID NOT NULL REFERENCES sports (id),
    CONSTRAINT pk_owner_application_sports PRIMARY KEY (application_id, sport_id)
);

CREATE TABLE owner_application_documents (
    id             UUID PRIMARY KEY,
    application_id UUID                     NOT NULL REFERENCES owner_applications (id) ON DELETE CASCADE,
    file_id        UUID                     NOT NULL REFERENCES files (id),
    document_type  VARCHAR(50)              NOT NULL,
    uploaded_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE commission_statements (
    id                UUID PRIMARY KEY,
    venue_id          UUID                     NOT NULL REFERENCES venues (id),
    period_month      DATE                     NOT NULL,
    total_received    DECIMAL(18, 2)           NOT NULL,
    commission_rate   DECIMAL(5, 4)            NOT NULL,
    commission_amount DECIMAL(18, 2)           NOT NULL,
    status            VARCHAR(30)              NOT NULL,
    issued_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    due_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_commission_statements_venue_month UNIQUE (venue_id, period_month),
    CONSTRAINT ck_commission_statements_status CHECK (status IN ('ISSUED', 'REMITTED', 'CONFIRMED'))
);

CREATE TABLE commission_lines (
    id                       UUID PRIMARY KEY,
    statement_id             UUID           NOT NULL REFERENCES commission_statements (id) ON DELETE CASCADE,
    booking_id               UUID           NOT NULL REFERENCES bookings (id),
    actual_received_snapshot DECIMAL(18, 2) NOT NULL,
    commission_rate          DECIMAL(5, 4)  NOT NULL,
    commission_amount        DECIMAL(18, 2) NOT NULL,
    CONSTRAINT uq_commission_lines_statement_booking UNIQUE (statement_id, booking_id)
);

CREATE TABLE commission_remittances (
    id             UUID PRIMARY KEY,
    statement_id   UUID                     NOT NULL REFERENCES commission_statements (id),
    amount         DECIMAL(18, 2)           NOT NULL,
    transferred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reference_code VARCHAR(150)             NOT NULL,
    proof_file_id  UUID                     REFERENCES files (id),
    verified_at    TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_commission_remittances_statement UNIQUE (statement_id)
);
