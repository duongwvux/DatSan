package vn.datsan.backend.booking.service;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name="datsan.jobs.enabled",havingValue="true",matchIfMissing=true)
public class ApprovalExpiryJob {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final OwnerBookingService bookings;

    @Scheduled(fixedDelay=60000)
    public void expireDue() {
        var ids = jdbc.queryForList("select id from bookings where status='PAID' and approval_deadline<=? order by approval_deadline",
                UUID.class,clock.instant().atOffset(ZoneOffset.UTC));
        for (var id : ids) {
            try {
                bookings.expireApproval(id);
            } catch (RuntimeException ex) {
                log.error("A3: could not expire booking {}",id,ex);
            }
        }
    }
}
