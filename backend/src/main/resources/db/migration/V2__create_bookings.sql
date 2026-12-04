-- REGISTER exists only in the UI. Both the booking and its history use persisted states.
CREATE DOMAIN booking_status AS VARCHAR(30)
    CHECK (VALUE IN ('HOLD', 'PAYMENT_GRACE', 'PAID', 'CONFIRMED', 'EXPIRED',
                     'CANCELLED', 'REFUNDED', 'NO_SHOW', 'COMPLETED'));

CREATE TABLE bookings (
    id                    UUID PRIMARY KEY,
    booking_code          VARCHAR(50) NOT NULL UNIQUE,
    -- The court and offer migrations must add the FKs when their parent tables exist.
    court_id              UUID NOT NULL,
    discount_code_id      UUID,
    booking_type          VARCHAR(30) NOT NULL,
    member_account_id     UUID REFERENCES users (id),
    created_by_account_id UUID NOT NULL REFERENCES users (id),
    status                booking_status NOT NULL,
    starts_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    hold_started_at       TIMESTAMP WITH TIME ZONE,
    grace_deadline        TIMESTAMP WITH TIME ZONE,
    paid_at               TIMESTAMP WITH TIME ZONE,
    approval_deadline     TIMESTAMP WITH TIME ZONE,
    confirmed_at          TIMESTAMP WITH TIME ZONE,
    cancelled_at          TIMESTAMP WITH TIME ZONE,
    result_recorded_at    TIMESTAMP WITH TIME ZONE,
    guest_attended        BOOLEAN,
    note                  TEXT,
    cancellation_reason   TEXT,
    CONSTRAINT ck_bookings_time_range CHECK (ends_at > starts_at),
    CONSTRAINT ck_bookings_account CHECK (
        (booking_type = 'MEMBER_BOOKING' AND member_account_id IS NOT NULL
            AND member_account_id = created_by_account_id)
        OR (booking_type = 'OWNER_GUEST_BOOKING' AND member_account_id IS NULL)
    ),
    CONSTRAINT ck_bookings_guest_status CHECK (
        booking_type <> 'OWNER_GUEST_BOOKING'
        OR status IN ('CONFIRMED', 'CANCELLED', 'REFUNDED', 'COMPLETED')
    )
);

CREATE INDEX ix_bookings_member_created ON bookings (member_account_id, created_at);

CREATE TABLE booking_invoices (
    id               UUID PRIMARY KEY,
    booking_id       UUID NOT NULL UNIQUE REFERENCES bookings (id),
    subtotal         DECIMAL(18,2) NOT NULL,
    discount_amount  DECIMAL(18,2) NOT NULL,
    total_amount     DECIMAL(18,2) NOT NULL,
    currency         CHAR(3) NOT NULL CHECK (currency = 'VND'),
    pricing_snapshot JSONB NOT NULL,
    issued_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_booking_invoices_amounts CHECK (
        subtotal >= 0 AND discount_amount BETWEEN 0 AND subtotal
        AND total_amount = subtotal - discount_amount
    )
);

CREATE TABLE booking_guest_details (
    booking_id          UUID PRIMARY KEY REFERENCES bookings (id),
    guest_full_name     VARCHAR(150) NOT NULL,
    guest_date_of_birth DATE NOT NULL,
    guest_phone         VARCHAR(25) NOT NULL
);

CREATE TABLE booking_status_events (
    id                    UUID PRIMARY KEY,
    booking_id            UUID NOT NULL REFERENCES bookings (id),
    from_status           booking_status,
    to_status             booking_status NOT NULL,
    reason_code           VARCHAR(50),
    note                  TEXT,
    changed_by_account_id UUID REFERENCES users (id),
    changed_at            TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX ix_booking_status_events_booking_changed
    ON booking_status_events (booking_id, changed_at);
