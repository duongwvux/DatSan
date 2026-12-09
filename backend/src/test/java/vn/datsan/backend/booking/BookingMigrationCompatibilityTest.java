package vn.datsan.backend.booking;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import static org.junit.jupiter.api.Assertions.*;

class BookingMigrationCompatibilityTest {
    @TempDir Path mainMigrations;

    @Test
    void appliesMissingBookingMigrationsAfterMainV9WithoutRenumbering() throws Exception {
        // Reproduce main before the TV2 merge: V1-V5, V8, V9 exist; V6/V7 and post-V9 migrations do not.
        var bookingFiles = Set.of("V6__member_booking_checkout.sql", "V7__owner_booking_requests.sql");
        int deferredMigrations = 0;
        try (var files = Files.list(Path.of("src/main/resources/db/migration"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".sql")).toList()) {
                String name = file.getFileName().toString();
                int majorVersion = Integer.parseInt(name.substring(1, name.indexOf('_')));
                if (!bookingFiles.contains(name) && majorVersion <= 9) {
                    Files.copy(file, mainMigrations.resolve(file.getFileName()));
                } else {
                    deferredMigrations++;
                }
            }
        }
        String url = "jdbc:h2:mem:migration_" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "")
                .locations("filesystem:" + mainMigrations, "classpath:db/vendor/h2").load().migrate();

        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yaml"));
        var properties = yaml.getObject();
        assertNotNull(properties);
        var merged = Flyway.configure().dataSource(url, "sa", "")
                .locations("classpath:db/migration", "classpath:db/vendor/h2")
                .outOfOrder(Boolean.parseBoolean(properties.getProperty("spring.flyway.out-of-order")))
                .load();
        assertEquals(deferredMigrations, merged.migrate().migrationsExecuted);
        merged.validate();
        assertEquals(0, merged.migrate().migrationsExecuted, "Restart must not replay applied V6/V7");
        try (var connection = merged.getConfiguration().getDataSource().getConnection();
             var statement = connection.createStatement()) {
            for (String table : Set.of("booking_create_requests", "owner_booking_requests", "reviews")) {
                try (var rows = statement.executeQuery("select count(*) from " + table)) {
                    assertTrue(rows.next());
                }
            }
        }
    }
}
