package vn.datsan.backend.booking;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.Filter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.datsan.backend.BackendApplication;
import vn.datsan.backend.auth.service.SessionService;

/** Test-classpath launcher for k6. Uses the real HTTP controllers, JWT verification and PostgreSQL. */
public class BookingLoadServer {
    public static void main(String[] args) throws Exception {
        // Check before Spring/Flyway can connect. Never accept a production URL through environment defaults.
        String url = java.util.Arrays.stream(args)
                .filter(arg -> arg.startsWith("--spring.datasource.url="))
                .map(arg -> arg.substring("--spring.datasource.url=".length())).findFirst().orElse("");
        if (!url.matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/datsan_loadtest")) {
            throw new IllegalArgumentException("An explicit loopback datsan_loadtest JDBC URL is required");
        }
        var application = new SpringApplication(BackendApplication.class, ThreadProbe.class);
        var context = application.run(args);
        try {
            var jdbc = context.getBean(JdbcTemplate.class);
            String database = jdbc.queryForObject("select current_database()", String.class);
            if (!"datsan_loadtest".equals(database)) {
                throw new IllegalStateException("Load fixtures require the dedicated datsan_loadtest database");
            }
            var sessions = context.getBean(SessionService.class);
            var json = context.getBean(ObjectMapper.class);
            UUID owner = account(jdbc);
            UUID venue = UUID.randomUUID();
            UUID sport = UUID.randomUUID();
            jdbc.update("insert into sports(id,name) values(?,?)", sport, "Load test " + sport);
            jdbc.update("""
                    insert into venues(id,owner_account_id,name,address,status,created_at)
                    values(?,?,'k6 venue','Local test','ACTIVE',now())
                    """, venue, owner);
            var members = new ArrayList<Map<String, Object>>();
            for (int index = 0; index < 100; index++) {
                UUID member = account(jdbc);
                members.add(Map.of("id", member, "token", sessions.create(member).accessToken(),
                        "warmupCourt", court(jdbc, venue, sport), "benchmarkCourt", court(jdbc, venue, sport)));
            }
            var fixture = new LinkedHashMap<String, Object>();
            fixture.put("members", members);
            fixture.put("raceCourt", court(jdbc, venue, sport));
            fixture.put("venueId", venue);
            fixture.put("keyPrefix", UUID.randomUUID().toString().substring(0, 8));
            fixture.put("startAt", LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2)
                    .atTime(8, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant().toString());
            fixture.put("virtualThreads", context.getEnvironment().getProperty("spring.threads.virtual.enabled", Boolean.class));
            Path output = Path.of(context.getEnvironment().getRequiredProperty("load.fixture"));
            Files.writeString(output, json.writeValueAsString(fixture));
        } catch (Exception ex) {
            context.close();
            throw ex;
        }
    }

    private static UUID account(JdbcTemplate jdbc) {
        UUID id = UUID.randomUUID();
        String email = id + "@k6.example.invalid";
        jdbc.update("""
                insert into users(id,full_name,email,normalized_email,status,created_at,updated_at,email_verified_at)
                values(?,'k6 member',?,?,'ACTIVE',now(),now(),now())
                """, id, email, email);
        jdbc.update("insert into user_roles(user_id,role) values(?,'MEMBER')", id);
        return id;
    }

    private static UUID court(JdbcTemplate jdbc, UUID venue, UUID sport) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into courts(id,venue_id,sport_id,court_name,status,created_at)
                values(?,?,?,?,'ACTIVE',now())
                """, id, venue, sport, "k6 " + id);
        for (int day = 1; day <= 7; day++) {
            jdbc.update("""
                    insert into court_opening_hours(id,court_id,weekday,opens_at,closes_at)
                    values(?,?,?,'06:00','23:00')
                    """, UUID.randomUUID(), id, day);
        }
        jdbc.update("""
                insert into court_price_rules(id,court_id,from_time,to_time,price_per_30min)
                values(?,?,'06:00','23:00',60000)
                """, UUID.randomUUID(), id);
        return id;
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class ThreadProbe {
        @Bean
        FilterRegistrationBean<Filter> threadProbe() {
            var registration = new FilterRegistrationBean<Filter>();
            registration.setFilter((request, response, chain) -> {
                ((jakarta.servlet.http.HttpServletResponse) response).setHeader("X-Load-Thread-Mode",
                        Thread.currentThread().isVirtual() ? "virtual" : "platform");
                chain.doFilter(request, response);
            });
            registration.addUrlPatterns("/api/v1/bookings");
            return registration;
        }
    }
}
