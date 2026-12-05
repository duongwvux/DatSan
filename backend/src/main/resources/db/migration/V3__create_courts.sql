CREATE TABLE courts (
    id          UUID PRIMARY KEY,
    -- Venue and sport migrations add the FKs when their tables exist.
    venue_id    UUID NOT NULL,
    sport_id    UUID NOT NULL,
    court_name  VARCHAR(150) NOT NULL,
    description TEXT,
    status      VARCHAR(30) NOT NULL CHECK (status IN ('ACTIVE', 'HIDDEN')),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_courts_venue_name UNIQUE (venue_id, court_name)
);
