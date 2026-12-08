-- UC-08, Q12: mỗi đơn COMPLETED của thành viên có tối đa một đánh giá, số sao nguyên 1–5.
-- V6, V7 dành cho migration đặt sân của TV2.
CREATE TABLE reviews (
    id                UUID PRIMARY KEY,
    booking_id        UUID NOT NULL UNIQUE REFERENCES bookings (id),
    member_account_id UUID NOT NULL REFERENCES users (id),
    rating            SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment           TEXT NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE
);

CREATE INDEX ix_reviews_member ON reviews (member_account_id);
