package com.samwan.mysfa.notifications.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EmailMessageTest {

    static final Instant NOW = Instant.parse("2026-12-10T09:00:00Z");
    static final Duration BACKOFF = Duration.ofMinutes(1);

    @Test
    void transientFailuresBackOffUntilTheLastAttempt() {
        EmailMessage m = message();
        assertThat(m.status()).isEqualTo(EmailStatus.PENDING);
        assertThat(m.nextAttemptAt()).isEqualTo(NOW);

        m.deliveryFailed(NOW, "Connection refused", false, 3, BACKOFF);
        assertThat(m.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
        m.deliveryFailed(NOW, "Connection refused", false, 3, BACKOFF);
        assertThat(m.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(4)));
        assertThat(m.status()).isEqualTo(EmailStatus.PENDING);

        m.deliveryFailed(NOW, "Connection refused", false, 3, BACKOFF);
        assertThat(m.status()).isEqualTo(EmailStatus.FAILED);
        assertThat(m.attempts()).isEqualTo(3);
        assertThat(m.nextAttemptAt()).isNull();
        assertThat(m.lastError()).isEqualTo("Connection refused");
    }

    @Test
    void permanentFailuresStopAtOnceAndCanBeRetriedByHand() {
        EmailMessage m = message();
        m.deliveryFailed(NOW, "550 No such user", true, 5, BACKOFF);
        assertThat(m.status()).isEqualTo(EmailStatus.FAILED);

        m.retry(NOW.plusSeconds(60));
        assertThat(m.status()).isEqualTo(EmailStatus.PENDING);
        assertThat(m.nextAttemptAt()).isEqualTo(NOW.plusSeconds(60));

        m.delivered(NOW.plusSeconds(61));
        assertThat(m.status()).isEqualTo(EmailStatus.SENT);
        assertThat(m.sentAt()).isEqualTo(NOW.plusSeconds(61));
        assertThat(m.lastError()).isNull();
        assertThatThrownBy(() -> m.retry(NOW)).isInstanceOfSatisfying(BusinessRuleViolation.class,
                e -> assertThat(e.code()).isEqualTo("email-not-failed"));
    }

    private static EmailMessage message() {
        return new EmailMessage(UuidV7.next(), EmailKind.VISIT_REMINDER, UUID.randomUUID(), "rep@example.com", "Hi", "Body",
                null, NOW);
    }
}
