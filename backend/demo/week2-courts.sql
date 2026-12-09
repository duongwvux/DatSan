-- PostgreSQL development fixture. psql stops on error; the seed is atomic.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL TIME ZONE 'Asia/Ho_Chi_Minh';
SET LOCAL client_encoding = 'UTF8';

CREATE TEMP TABLE demo_catalog (
    n integer PRIMARY KEY, name text, address text, district text,
    latitude numeric, longitude numeric, sports text[]
) ON COMMIT DROP;

INSERT INTO demo_catalog VALUES
    (1, 'Sân cầu lông Thành Công', '12 Nguyễn Chí Thanh, Đống Đa, Hà Nội', 'Đống Đa', 21.0245, 105.8095, ARRAY['Cầu lông']),
    (2, 'Pickleball Hub Cầu Giấy', '88 Trần Thái Tông, Cầu Giấy, Hà Nội', 'Cầu Giấy', 21.0333, 105.7896, ARRAY['Pickleball']),
    (3, 'Sân bóng Mỹ Đình Arena', '3 Lê Đức Thọ, Nam Từ Liêm, Hà Nội', 'Nam Từ Liêm', 21.0205, 105.7638, ARRAY['Bóng đá 5 người', 'Bóng đá 7 người']),
    (4, 'CLB Cầu lông & Pickleball Hoàng Mai', '45 Tam Trinh, Hoàng Mai, Hà Nội', 'Hoàng Mai', 20.9876, 105.8623, ARRAY['Cầu lông', 'Pickleball']),
    (5, 'Sân bóng Hồ Tây', '120 Lạc Long Quân, Tây Hồ, Hà Nội', 'Tây Hồ', 21.0583, 105.8103, ARRAY['Bóng đá 5 người']),
    (6, 'Nhà thi đấu cầu lông Thanh Xuân', '214 Nguyễn Trãi, Thanh Xuân, Hà Nội', 'Thanh Xuân', 20.9967, 105.8079, ARRAY['Cầu lông']),
    (7, 'Sân pickleball Long Biên', '27 Nguyễn Văn Cừ, Long Biên, Hà Nội', 'Long Biên', 21.0453, 105.8768, ARRAY['Pickleball']),
    (8, 'Sân bóng Kim Liên', '5 Phạm Ngọc Thạch, Đống Đa, Hà Nội', 'Đống Đa', 21.0069, 105.8338, ARRAY['Bóng đá 5 người', 'Bóng đá 7 người']),
    (9, 'Sân cầu lông Trần Duy Hưng', '96 Trần Duy Hưng, Cầu Giấy, Hà Nội', 'Cầu Giấy', 21.0108, 105.8003, ARRAY['Cầu lông', 'Pickleball']),
    (10, 'Sân bóng đá Thượng Đình', '129 Nguyễn Trãi, Thanh Xuân, Hà Nội', 'Thanh Xuân', 20.9989, 105.8155, ARRAY['Bóng đá 7 người']);

-- IDs are stable across runs. Venue and court UUIDs match frontend/mocks/db.ts.
CREATE TEMP VIEW demo_venues AS
SELECT c.*, ('0b6f2c1e-1a0e-4f7e-9d7c-' || lpad(n::text, 12, '0'))::uuid AS venue_id,
       md5('datsan-week2-owner-' || n)::uuid AS owner_id
FROM demo_catalog c;

INSERT INTO users (id, full_name, email, normalized_email, status, created_at, updated_at)
SELECT owner_id, 'Chủ sân mẫu ' || n, 'owner' || n || '@week2.example.invalid',
       'owner' || n || '@week2.example.invalid', 'ACTIVE', now(), now()
FROM demo_venues
UNION ALL
SELECT md5('datsan-week2-member')::uuid, 'Người chơi mẫu', 'member@week2.example.invalid',
       'member@week2.example.invalid', 'ACTIVE', now(), now()
ON CONFLICT (id) DO NOTHING;

INSERT INTO user_roles (user_id, role)
SELECT owner_id, 'OWNER' FROM demo_venues
UNION ALL SELECT md5('datsan-week2-member')::uuid, 'MEMBER'
ON CONFLICT (user_id, role) DO NOTHING;

INSERT INTO sports (id, name)
SELECT DISTINCT md5('datsan-week2-sport-' || sport)::uuid, sport
FROM demo_catalog CROSS JOIN LATERAL unnest(sports) AS sport
ON CONFLICT (name) DO NOTHING;

INSERT INTO venues (id, owner_account_id, name, address, district, latitude, longitude, status, created_at)
SELECT venue_id, owner_id, name, address, district, latitude, longitude, 'ACTIVE', now()
FROM demo_venues ON CONFLICT (id) DO NOTHING;

CREATE TEMP VIEW demo_courts AS
WITH numbered AS (
    SELECT v.*, sport, s.id AS sport_id, copy_no,
           row_number() OVER (PARTITION BY n ORDER BY sport_order, copy_no) AS court_no
    FROM demo_venues v
    CROSS JOIN LATERAL unnest(v.sports) WITH ORDINALITY AS listed(sport, sport_order)
    JOIN sports s ON s.name = sport
    CROSS JOIN LATERAL generate_series(1, CASE sport WHEN 'Cầu lông' THEN 4 WHEN 'Pickleball' THEN 3 ELSE 2 END) AS copy_no
)
SELECT *, (left(venue_id::text, 32) || lpad(court_no::text, 2, '0') || 'c' || (n - 1))::uuid AS court_id
FROM numbered;

INSERT INTO courts (id, venue_id, sport_id, court_name, status, created_at)
SELECT court_id, venue_id, sport_id,
       CASE sport WHEN 'Bóng đá 5 người' THEN 'Sân 5 số ' || copy_no
                  WHEN 'Bóng đá 7 người' THEN 'Sân 7 số ' || copy_no
                  ELSE 'Sân ' || court_no END,
       'ACTIVE', now()
FROM demo_courts ON CONFLICT (id) DO NOTHING;

INSERT INTO court_opening_hours (id, court_id, weekday, opens_at, closes_at, is_closed)
SELECT md5(court_id::text || ':weekday:' || day_no)::uuid, court_id, day_no,
       CASE WHEN n = 1 AND day_no = 7 THEN time '07:00' ELSE time '06:00' END,
       CASE WHEN n = 1 AND day_no = 7 THEN time '21:00'
            WHEN sport LIKE 'Bóng đá%' THEN time '23:00' ELSE time '22:00' END, false
FROM demo_courts CROSS JOIN generate_series(1, 7) AS day_no
ON CONFLICT (court_id, weekday) DO NOTHING;

-- Tomorrow in Vietnam, on court 1 at Thành Công. Codes identify the demo date.
WITH scenarios(status, start_time) AS (
    VALUES ('HOLD', time '08:00'), ('CONFIRMED', time '10:00'), ('CANCELLED', time '14:00')
), samples AS (
    SELECT status, (current_date + 1 + start_time)::timestamptz AS starts_at,
           'W2-' || to_char(current_date + 1, 'YYYYMMDD') || '-' || status AS code,
           md5('datsan-week2-member')::uuid AS member_id, court_id
    FROM scenarios CROSS JOIN demo_courts WHERE n = 1 AND court_no = 1
)
INSERT INTO bookings (id, booking_code, court_id, booking_type, member_account_id, created_by_account_id,
                      status, starts_at, ends_at, created_at, hold_started_at, paid_at, approval_deadline,
                      confirmed_at, cancelled_at)
SELECT md5(code)::uuid, code, court_id, 'MEMBER_BOOKING', member_id, member_id,
       status, starts_at, starts_at + interval '1 hour', now(), now(),
       CASE WHEN status = 'CONFIRMED' THEN now() END,
       CASE WHEN status = 'CONFIRMED' THEN least(now() + interval '24 hours', starts_at - interval '2 hours') END,
       CASE WHEN status = 'CONFIRMED' THEN now() END, CASE WHEN status = 'CANCELLED' THEN now() END
FROM samples ON CONFLICT (id) DO NOTHING;

INSERT INTO court_blocks (id, court_id, starts_at, ends_at, reason, created_by_account_id)
SELECT md5('datsan-week2-maintenance-' || (current_date + 1))::uuid, court_id,
       current_date + 1 + time '12:00', current_date + 1 + time '13:00', 'Bảo trì mặt sân', owner_id
FROM demo_courts WHERE n = 1 AND court_no = 1
ON CONFLICT (id) DO NOTHING;

-- A complete rate schedule for exercising quotes and holds on the demo courts.
INSERT INTO court_price_rules (id, court_id, from_time, to_time, price_per_30min)
SELECT md5('demo-rate-' || court_id)::uuid, court_id, time '00:00', time '23:59', 60000
FROM demo_courts
ON CONFLICT (id) DO NOTHING;

SELECT current_date + 1 AS demo_date, court_id AS demo_court FROM demo_courts WHERE n = 1 AND court_no = 1;
DROP VIEW demo_courts, demo_venues;
COMMIT;
