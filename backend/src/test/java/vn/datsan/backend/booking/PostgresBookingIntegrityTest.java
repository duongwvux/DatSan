package vn.datsan.backend.booking;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

// The runner must supply a dedicated, disposable database, never a development or production URL.
@EnabledIfEnvironmentVariable(named="DATSAN_TEST_PG_URL", matches=".+")
class PostgresBookingIntegrityTest extends BookingIntegrityTest {
    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> System.getenv("DATSAN_TEST_PG_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("DATSAN_TEST_PG_USER"));
        properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("DATSAN_TEST_PG_PASSWORD",""));
    }

    @Test
    void databaseRejectsOverlapEvenWhenServiceLockIsBypassed() {
        insertDirect(0,3600,"HOLD");
        var failure = assertThrows(DataIntegrityViolationException.class, () -> insertDirect(1800,5400,"PAID"));
        assertEquals("23P01", ((java.sql.SQLException)failure.getMostSpecificCause()).getSQLState());
        insertDirect(3600,7200,"CONFIRMED");
        insertDirect(0,3600,"EXPIRED");
        assertEquals(3,jdbc.queryForObject("select count(*) from bookings where court_id=?",Integer.class,court));
    }

    private void insertDirect(long from, long to, String status) {
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbc.update("""
                insert into bookings(id,booking_code,court_id,booking_type,member_account_id,created_by_account_id,
                status,starts_at,ends_at,created_at,hold_started_at,grace_deadline)
                values(?,?,?,'MEMBER_BOOKING',?,?,?,?,?,?,?,?)
                """,id,id.toString(),court,member,member,status,start.plusSeconds(from).atOffset(ZoneOffset.UTC),
                start.plusSeconds(to).atOffset(ZoneOffset.UTC),now,now,now.plusSeconds(390));
    }
}
