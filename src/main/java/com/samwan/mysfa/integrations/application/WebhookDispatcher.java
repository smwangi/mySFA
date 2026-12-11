package com.samwan.mysfa.integrations.application;

import com.samwan.mysfa.integrations.domain.WebhookDelivery;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryAttempt;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryAttemptRepository;
import com.samwan.mysfa.integrations.domain.WebhookDeliveryRepository;
import com.samwan.mysfa.integrations.domain.WebhookSubscription;
import com.samwan.mysfa.integrations.domain.WebhookSubscriptionRepository;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends due deliveries. Each is claimed, sent and recorded in its own transaction with a row
 * lock, so several app instances can dispatch side by side without sending one twice at once.
 * Delivery is at least once: a receiver may see a delivery again (same {@code webhook-id}) if
 * mySFA stops between sending it and recording the answer.
 *
 * <p>Any 2xx answer is success. 410 Gone means the receiver is gone for good: the delivery fails
 * and the subscription is switched off. Anything else (other statuses, timeouts, network errors)
 * is retried with backoff.
 */
@Service
public class WebhookDispatcher {

    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcher.class);

    private final WebhookDeliveryRepository deliveries;
    private final WebhookDeliveryAttemptRepository attempts;
    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookSender sender;
    private final WebhookUrlPolicy urls;
    private final IntegrationsProperties.Webhooks settings;
    private final TransactionTemplate tx;
    private final Clock clock;

    WebhookDispatcher(WebhookDeliveryRepository deliveries, WebhookDeliveryAttemptRepository attempts,
            WebhookSubscriptionRepository subscriptions, WebhookSender sender, WebhookUrlPolicy urls,
            IntegrationsProperties properties, TransactionTemplate tx, Clock clock) {
        this.deliveries = deliveries;
        this.attempts = attempts;
        this.subscriptions = subscriptions;
        this.sender = sender;
        this.urls = urls;
        this.settings = properties.webhooks();
        this.tx = tx;
        this.clock = clock;
    }

    /** Sends up to one batch of due deliveries. @return how many were tried */
    public int dispatchDue() {
        int tried = 0;
        while (tried < settings.batchSize() && Boolean.TRUE.equals(tx.execute(status -> sendNext()))) {
            tried++;
        }
        return tried;
    }

    /** Forgets finished deliveries older than the retention period. @return how many */
    @Transactional
    public int purgeFinished() {
        return deliveries.deleteFinishedBefore(Instant.now(clock).minus(settings.retention()));
    }

    private boolean sendNext() {
        Optional<WebhookDelivery> next = deliveries.claimNextDue(Instant.now(clock));
        if (next.isEmpty()) {
            return false;
        }
        WebhookDelivery delivery = next.get();
        WebhookSubscription subscription = subscriptions.findById(delivery.subscriptionId()).orElseThrow();
        URI url = URI.create(subscription.url());
        Instant at = Instant.now(clock);

        String refusal = urls.refusal(url);
        WebhookSender.Result result;
        if (refusal != null) {
            result = new WebhookSender.Result(null, refusal, 0);
        } else {
            long timestamp = at.getEpochSecond();
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("content-type", "application/json");
            headers.put("user-agent", "mySFA-Webhooks/1");
            headers.put("webhook-id", delivery.getId().toString());
            headers.put("webhook-timestamp", Long.toString(timestamp));
            headers.put("webhook-signature",
                    WebhookSigner.signatures(subscription.signingSecrets(at), delivery.getId().toString(), timestamp, delivery.payload()));
            try {
                result = sender.post(url, headers, delivery.payload());
            } catch (RuntimeException e) {
                result = new WebhookSender.Result(null, e.toString(), 0);
            }
        }

        Instant done = Instant.now(clock);
        if (result.succeeded()) {
            delivery.delivered(done);
        } else {
            boolean gone = Integer.valueOf(410).equals(result.statusCode());
            String error = result.statusCode() == null ? result.response() : "HTTP " + result.statusCode();
            delivery.failed(done, error, gone, settings.maxAttempts(), settings.retryBackoff(), settings.maxBackoff());
            if (gone) {
                subscription.deactivate("The receiver answered 410 Gone on " + done + "; switched off.");
                subscriptions.save(subscription);
            }
            log.warn("Webhook delivery {} ({}) to {} failed (attempt {}, {}): {}", delivery.getId(), delivery.eventType(),
                    url.getHost(), delivery.attempts(), delivery.status(), error);
        }
        attempts.save(new WebhookDeliveryAttempt(UuidV7.next(), delivery.getId(), at, result.succeeded(), result.statusCode(),
                result.durationMs(), result.response()));
        deliveries.save(delivery);
        return true;
    }
}
