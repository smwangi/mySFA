package com.samwan.mysfa.integrations.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the webhook dispatcher and the clean-up on a timer. Off when
 * {@code mysfa.integrations.jobs.enabled=false} (the test suite drives them by hand).
 */
@Component
@ConditionalOnProperty(name = "mysfa.integrations.jobs.enabled", havingValue = "true", matchIfMissing = true)
class IntegrationJobs {

    private final WebhookDispatcher dispatcher;

    IntegrationJobs(WebhookDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${mysfa.integrations.jobs.dispatch-interval:PT10S}")
    void dispatch() {
        dispatcher.dispatchDue();
    }

    @Scheduled(fixedDelayString = "${mysfa.integrations.jobs.purge-interval:PT6H}", initialDelayString = "PT5M")
    void purge() {
        dispatcher.purgeFinished();
    }
}
