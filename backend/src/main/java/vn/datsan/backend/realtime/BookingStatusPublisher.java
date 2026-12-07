package vn.datsan.backend.realtime;

import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.datsan.backend.booking.event.BookingStatusChanged;
import static vn.datsan.backend.booking.entity.BookingStatus.*;

@Component
@RequiredArgsConstructor
public class BookingStatusPublisher {
    private final SimpMessagingTemplate messaging;
    private final CourtAvailabilityPublisher courts;
    private final JdbcTemplate jdbc;

    @TransactionalEventListener
    public void afterCommit(BookingStatusChanged event) {
        var update = Map.of("eventId",event.eventId(),"bookingId",event.bookingId(),"status",event.toStatus());
        if (event.memberAccountId() != null)
            messaging.convertAndSendToUser(event.memberAccountId().toString(),"/queue/bookings",update);
        var owners = jdbc.queryForList("""
                select v.owner_account_id from venues v join courts c on c.venue_id=v.id where c.id=?
                """,UUID.class,event.courtId());
        for (UUID owner : owners)
            messaging.convertAndSendToUser(owner.toString(),"/queue/owner-bookings",update);

        // CANCELLED -> REFUNDED has already released the slot.
        if (event.fromStatus() == CANCELLED && event.toStatus() == REFUNDED) return;
        boolean free = switch (event.toStatus()) {
            case CANCELLED, EXPIRED, REFUNDED, COMPLETED, NO_SHOW -> true;
            default -> false;
        };
        courts.afterCommit(new CourtAvailabilityChanged(event.eventId(),event.courtId(),event.startsAt(),event.endsAt(),free));
    }
}
