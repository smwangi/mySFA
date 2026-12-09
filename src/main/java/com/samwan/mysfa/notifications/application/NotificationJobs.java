package com.samwan.mysfa.notifications.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the dispatcher and the visit alerts on a timer. Off when
 * {@code mysfa.notifications.jobs.enabled=false} (the test suite drives them by hand).
 */
@Component
@ConditionalOnProperty(name = "mysfa.notifications.jobs.enabled", havingValue = "true", matchIfMissing = true)
class NotificationJobs {

    private final EmailDispatcher dispatcher;
    private final VisitAlerts alerts;

    NotificationJobs(EmailDispatcher dispatcher, VisitAlerts alerts) {
        this.dispatcher = dispatcher;
        this.alerts = alerts;
    }

    @Scheduled(fixedDelayString = "${mysfa.notifications.jobs.dispatch-interval:PT15S}")
    void dispatch() {
        dispatcher.dispatchDue();
    }

    @Scheduled(fixedDelayString = "${mysfa.notifications.jobs.alerts-interval:PT5M}", initialDelayString = "PT30S")
    void alerts() {
        try {
            alerts.queueDue();
        } catch (DataIntegrityViolationException e) {
            // Another instance queued the same alert first (dedup key); the next run picks up the rest.
        }
    }
}
