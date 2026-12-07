-- One-time PostgreSQL upgrade for a TV2 development database that already applied
-- V5__member_booking_checkout.sql before main assigned V5 to the payment module.
-- Stop the application and back up the database first. Run with the application's
-- schema/search_path. Then start once with SPRING_FLYWAY_OUT_OF_ORDER=true so
-- Flyway applies payment V5/V5.1 before V7. Remove the override after migration.
-- Databases created from main or from scratch do not need this script.
BEGIN;
LOCK TABLE flyway_schema_history IN EXCLUSIVE MODE;
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM flyway_schema_history
        WHERE version='5' AND script='V5__member_booking_checkout.sql'
          AND success AND checksum=437724629
    ) OR EXISTS (
        SELECT 1 FROM flyway_schema_history WHERE version IN ('5.1','6','7')
    ) OR to_regclass('payment_transactions') IS NOT NULL THEN
        RAISE EXCEPTION 'Expected the original TV2 V5 checkout migration only. No changes applied.';
    END IF;
    UPDATE flyway_schema_history SET version='6', script='V6__member_booking_checkout.sql'
    WHERE version='5' AND script='V5__member_booking_checkout.sql';
END;
$$;
COMMIT;
