CREATE TABLE owner_booking_requests (
    owner_id UUID NOT NULL REFERENCES users(id),
    route VARCHAR(120) NOT NULL,
    request_key UUID NOT NULL,
    request_body TEXT NOT NULL,
    response_body TEXT NOT NULL,
    PRIMARY KEY (owner_id, route, request_key)
);

CREATE INDEX ix_booking_paid_deadline ON bookings(status, approval_deadline);
CREATE INDEX ix_booking_member_quota ON bookings(member_account_id, status, created_at);
