-- V3 allowed courts before a venue or sport catalog existed.
ALTER TABLE courts ADD CONSTRAINT fk_courts_venue FOREIGN KEY (venue_id) REFERENCES venues (id) NOT VALID;
ALTER TABLE courts ADD CONSTRAINT fk_courts_sport FOREIGN KEY (sport_id) REFERENCES sports (id) NOT VALID;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM courts) THEN
        ALTER TABLE courts VALIDATE CONSTRAINT fk_courts_venue;
        ALTER TABLE courts VALIDATE CONSTRAINT fk_courts_sport;
    END IF;
END;
$$;
