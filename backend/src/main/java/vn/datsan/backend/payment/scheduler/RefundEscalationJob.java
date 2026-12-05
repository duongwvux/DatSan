package vn.datsan.backend.payment.scheduler;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import vn.datsan.backend.payment.service.RefundService;

/** Kích hoạt A4 mỗi 5 phút; logic nằm ở {@link RefundService#escalateOverdue}. */
@Component
@ConditionalOnProperty(name = "datsan.jobs.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class RefundEscalationJob {
    private static final Logger log = LoggerFactory.getLogger(RefundEscalationJob.class);

    private final RefundService refunds;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${datsan.jobs.refund-escalation-delay:PT5M}", initialDelayString = "PT1M")
    public void escalateOverdueRefunds() {
        int escalated = refunds.escalateOverdue(clock.instant());

        if (escalated > 0) {
            log.info("A4: escalated {} overdue refund(s) to admins", escalated);
        }
    }
}
