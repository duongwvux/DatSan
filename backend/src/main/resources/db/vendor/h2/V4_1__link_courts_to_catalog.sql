ALTER TABLE courts ADD CONSTRAINT fk_courts_venue FOREIGN KEY (venue_id) REFERENCES venues (id);
ALTER TABLE courts ADD CONSTRAINT fk_courts_sport FOREIGN KEY (sport_id) REFERENCES sports (id);
