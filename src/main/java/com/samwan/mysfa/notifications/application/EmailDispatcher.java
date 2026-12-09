package com.samwan.mysfa.notifications.application;

import com.samwan.mysfa.notifications.domain.DeliveryAttempt;
import com.samwan.mysfa.notifications.domain.DeliveryAttemptRepository;
import com.samwan.mysfa.notifications.domain.EmailMessage;
import com.samwan.mysfa.notifications.domain.EmailMessageRepository;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends due messages from the outbox. Each message is claimed, sent and recorded in its own
 * transaction with a row lock, so several app instances can dispatch side by side without sending
 * a message twice.
 */
@Service
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);

    private final EmailMessageRepository messages;
    private final DeliveryAttemptRepository attempts;
    private final EmailSender sender;
    private final NotificationProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    EmailDispatcher(EmailMessageRepository messages, DeliveryAttemptRepository attempts, EmailSender sender,
            NotificationProperties properties, TransactionTemplate tx, Clock clock) {
        this.messages = messages;
        this.attempts = attempts;
        this.sender = sender;
        this.properties = properties;
        this.tx = tx;
        this.clock = clock;
    }

    /** Sends up to one batch of due messages. @return how many were tried */
    public int dispatchDue() {
        int tried = 0;
        while (tried < properties.batchSize() && Boolean.TRUE.equals(tx.execute(status -> sendNext()))) {
            tried++;
        }
        return tried;
    }

    private boolean sendNext() {
        Optional<EmailMessage> next = messages.claimNextDue(Instant.now(clock));
        if (next.isEmpty()) {
            return false;
        }
        EmailMessage message = next.get();
        EmailSender.Result result;
        try {
            result = sender.send(message.recipient(), message.subject(), message.body());
        } catch (RuntimeException e) {
            result = EmailSender.Result.failed(false, null, e.toString());
        }
        Instant at = Instant.now(clock);
        if (result.accepted()) {
            message.delivered(at);
        } else {
            message.deliveryFailed(at, result.text(), result.permanent(), properties.maxAttempts(), properties.retryBackoff());
            log.warn("Email {} to user {} not sent (attempt {}, {}): {}", message.getId(), message.recipientUserId(),
                    message.attempts(), message.status(), result.text());
        }
        attempts.save(new DeliveryAttempt(UuidV7.next(), message.getId(), at, result.accepted(), result.code(), result.text()));
        messages.save(message);
        return true;
    }
}
