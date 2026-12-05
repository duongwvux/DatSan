ALTER TABLE bookings ADD CONSTRAINT fk_bookings_court
    FOREIGN KEY (court_id) REFERENCES courts (id);
