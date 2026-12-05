CREATE EXTENSION IF NOT EXISTS btree_gist;

-- The end is exclusive so two bookings on the same court can meet at a boundary.
ALTER TABLE bookings ADD CONSTRAINT bookings_no_overlapping_active_slots
    EXCLUDE USING gist (
        court_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status IN ('HOLD', 'PAYMENT_GRACE', 'PAID', 'CONFIRMED'));

-- Q13: expiry releases a discount code, cancellation does not.
CREATE UNIQUE INDEX uq_bookings_used_discount ON bookings (discount_code_id)
    WHERE discount_code_id IS NOT NULL AND status <> 'EXPIRED';
