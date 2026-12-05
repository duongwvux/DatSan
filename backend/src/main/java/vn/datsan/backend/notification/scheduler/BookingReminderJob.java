package vn.datsan.backend.notification.scheduler;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.notification.service.BookingReminderService;

/** Kích hoạt A5 (15 phút) và A6 (5 phút); logic nằm ở {@link BookingReminderService}. */
@Component
@ConditionalOnProperty(name = "datsan.jobs.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class BookingReminderJob {
    private static final Logger log = LoggerFactory.getLogger(BookingReminderJob.class);

    private final BookingReminderService reminders;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${datsan.jobs.result-reminder-delay:PT15M}", initialDelayString = "PT1M")
    public void remindPendingResults() {
        int sent = reminders.remindPendingResults(clock.instant());

        if (sent > 0) {
            log.info("A5: reminded owners to record results for {} booking(s)", sent);
        }
    }

    @Scheduled(fixedDelayString = "${datsan.jobs.start-reminder-delay:PT5M}", initialDelayString = "PT1M")
    public void remindUpcomingBookings() {
        int sent = reminders.remindUpcomingBookings(clock.instant());

        if (sent > 0) {
            log.info("A6: sent {} start reminder email(s)", sent);
        }
    }
}
