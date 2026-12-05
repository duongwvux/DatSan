-- V2 allowed bookings before the court catalog existed. Enforce all new
-- references immediately, preserving old rows until their courts are imported.
ALTER TABLE bookings ADD CONSTRAINT fk_bookings_court
    FOREIGN KEY (court_id) REFERENCES courts (id) NOT VALID;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM bookings) THEN
        ALTER TABLE bookings VALIDATE CONSTRAINT fk_bookings_court;
    END IF;
END;
$$;
