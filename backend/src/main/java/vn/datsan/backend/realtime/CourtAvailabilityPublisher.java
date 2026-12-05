package vn.datsan.backend.realtime;

import java.time.ZoneId;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class CourtAvailabilityPublisher {
    private static final ZoneId COURT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener
    public void afterCommit(CourtAvailabilityChanged event) {
        var day = event.startAt().atZone(COURT_ZONE).toLocalDate();
        var lastDay = event.endAt().minusNanos(1).atZone(COURT_ZONE).toLocalDate();
        String court = "/topic/courts/" + event.courtId();
        while (!day.isAfter(lastDay)) {
            messaging.convertAndSend(court + "/availability/" + day, event);
            messaging.convertAndSend(court + "/" + day, event);
            day = day.plusDays(1);
        }
    }
}
