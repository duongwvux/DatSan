CREATE TABLE sports (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE venues (
    id UUID PRIMARY KEY,
    owner_account_id UUID NOT NULL UNIQUE REFERENCES users (id),
    approved_application_id UUID UNIQUE,
    name VARCHAR(255) NOT NULL,
    address TEXT NOT NULL,
    district VARCHAR(100),
    latitude DECIMAL(10,7),
    longitude DECIMAL(10,7),
    contact_phone VARCHAR(25),
    area_m2 DECIMAL(12,2),
    description TEXT,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE court_opening_hours (
    id UUID PRIMARY KEY,
    court_id UUID NOT NULL REFERENCES courts (id),
    weekday SMALLINT NOT NULL CHECK (weekday BETWEEN 1 AND 7),
    opens_at TIME NOT NULL,
    closes_at TIME NOT NULL,
    is_closed BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (court_id, weekday),
    CHECK (is_closed OR opens_at < closes_at)
);

CREATE TABLE court_blocks (
    id UUID PRIMARY KEY,
    court_id UUID NOT NULL REFERENCES courts (id),
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reason TEXT,
    created_by_account_id UUID NOT NULL REFERENCES users (id),
    CHECK (starts_at < ends_at)
);
CREATE INDEX ix_court_blocks_schedule ON court_blocks (court_id, starts_at, ends_at);
