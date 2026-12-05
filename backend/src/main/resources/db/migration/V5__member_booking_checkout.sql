CREATE TABLE court_price_rules (
    id UUID PRIMARY KEY,
    court_id UUID NOT NULL REFERENCES courts(id),
    weekday SMALLINT CHECK (weekday BETWEEN 1 AND 7),
    from_time TIME NOT NULL,
    to_time TIME NOT NULL,
    price_per_30min DECIMAL(18,2) NOT NULL CHECK (price_per_30min >= 0),
    valid_from DATE, valid_until DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (from_time < to_time)
);
CREATE INDEX ix_price_court ON court_price_rules(court_id);

CREATE TABLE discount_codes (
    id UUID PRIMARY KEY, venue_id UUID NOT NULL REFERENCES venues(id),
    code VARCHAR(60) NOT NULL UNIQUE,
    discount_percent DECIMAL(5,2) NOT NULL CHECK (discount_percent BETWEEN 0 AND 100),
    valid_from TIMESTAMP WITH TIME ZONE NOT NULL, valid_until TIMESTAMP WITH TIME ZONE NOT NULL,
    approval_status VARCHAR(30) NOT NULL
);
CREATE TABLE discount_code_courts (
    discount_code_id UUID REFERENCES discount_codes(id), court_id UUID REFERENCES courts(id),
    PRIMARY KEY(discount_code_id, court_id)
);
CREATE TABLE blacklist_entries (
    id UUID PRIMARY KEY, venue_id UUID NOT NULL REFERENCES venues(id),
    member_account_id UUID NOT NULL REFERENCES users(id),
    reason TEXT NOT NULL, blocked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    unblocked_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX ix_blacklist_member ON blacklist_entries(venue_id, member_account_id);
CREATE TABLE booking_create_requests (
    member_id UUID REFERENCES users(id), request_key UUID NOT NULL,
    request_body TEXT NOT NULL, response_body TEXT NOT NULL,
    PRIMARY KEY(member_id, request_key)
);
