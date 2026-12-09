package com.samwan.mysfa.fieldwork.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.fieldwork.VisitAssigned;
import com.samwan.mysfa.fieldwork.VisitCompleted;
import com.samwan.mysfa.fieldwork.VisitScheduled;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class VisitTest {

    static final Instant START = Instant.parse("2026-12-10T09:00:00Z");
    static final Instant END = Instant.parse("2026-12-10T10:00:00Z");
    static final Instant NOW = Instant.parse("2026-12-10T09:05:00Z");
    static final UUID LEAD = UUID.randomUUID();

    @Test
    void scheduledVisitsEndAfterTheyStart() {
        Visit visit = visit();
        assertThat(visit.status()).isEqualTo(VisitStatus.SCHEDULED);
        assertThat(events(visit)).first().isInstanceOf(VisitScheduled.class);
        assertThat(events(visit)).last().isEqualTo(new VisitAssigned(visit.getId(), visit.accountId(), "Demo", START, END,
                Set.of(LEAD)));
        assertRule(() -> new Visit(UuidV7.next(), UUID.randomUUID(), "Demo", LEAD, END, START), "invalid-schedule");
        assertRule(() -> new Visit(UuidV7.next(), UUID.randomUUID(), "Demo", LEAD, START, START), "invalid-schedule");
    }

    @Test
    void checkInThenComplete() {
        Visit visit = visit();
        visit.checkIn(NOW, new GeoPoint(new BigDecimal("-1.2863891"), new BigDecimal("36.8172")));
        assertThat(visit.status()).isEqualTo(VisitStatus.IN_PROGRESS);
        assertThat(visit.checkInLocation().latitude()).isEqualByComparingTo("-1.286389");
        assertRule(() -> visit.checkIn(NOW, null), "already-checked-in");
        assertRule(() -> visit.postpone(START.plusSeconds(86400), END.plusSeconds(86400)), "visit-in-progress");

        visit.complete(NOW.plusSeconds(1800), "Agreed a pilot");
        assertThat(visit.status()).isEqualTo(VisitStatus.COMPLETED);
        assertThat(visit.notes()).isEqualTo("Agreed a pilot");
        assertThat(events(visit)).last().isInstanceOf(VisitCompleted.class);
        assertRule(() -> visit.complete(NOW, null), "visit-completed");
        assertRule(() -> visit.cancel(NOW, null), "visit-completed");
    }

    @Test
    void aPastVisitCanBeLoggedWithoutCheckIn() {
        Visit visit = visit();
        visit.describe("Demo", null, "Notes so far");
        visit.complete(NOW, null);
        assertThat(visit.notes()).isEqualTo("Notes so far");
        assertThat(visit.checkedInAt()).isNull();
    }

    @Test
    void postponingMovesTheScheduleAndCounts() {
        Visit visit = visit();
        Visit.Schedule before = visit.postpone(START.plusSeconds(3600), END.plusSeconds(3600));
        assertThat(before).isEqualTo(new Visit.Schedule(START, END));
        assertThat(visit.postponements()).isEqualTo(1);
        assertThat(visit.scheduledStart()).isEqualTo(START.plusSeconds(3600));
        assertRule(() -> visit.postpone(START.plusSeconds(3600), END.plusSeconds(3600)), "same-schedule");
        assertRule(() -> visit.postpone(END, START), "invalid-schedule");
        assertThat(visit.postponements()).isEqualTo(1);
    }

    @Test
    void cancelledIsFinal() {
        Visit visit = visit();
        visit.cancel(NOW, "Client closed");
        assertThat(visit.cancelReason()).isEqualTo("Client closed");
        assertRule(() -> visit.checkIn(NOW, null), "visit-cancelled");
        assertRule(() -> visit.postpone(START.plusSeconds(60), END.plusSeconds(60)), "visit-cancelled");
    }

    @Test
    void theLeadIsNeverAnAttendee() {
        Visit visit = visit();
        UUID colleague = UUID.randomUUID();
        visit.invite(List.of(LEAD, colleague));
        assertThat(visit.attendeeIds()).containsExactly(colleague);
        assertThat(visit.involves(colleague)).isTrue();
        visit.reassignTo(colleague);
        assertThat(visit.attendeeIds()).isEmpty();
        assertThat(visit.involves(LEAD)).isFalse();
    }

    @Test
    void onlyPeopleJoiningAnOpenVisitAreAnnounced() {
        Visit visit = visit();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        visit.invite(List.of(first));
        visit.invite(List.of(first, second));
        visit.reassignTo(LEAD);
        assertThat(events(visit).stream().filter(VisitAssigned.class::isInstance).map(e -> ((VisitAssigned) e).userIds()))
                .containsExactly(Set.of(LEAD), Set.of(first), Set.of(second));

        visit.reassignTo(first);
        assertThat(events(visit)).last().extracting(e -> ((VisitAssigned) e).userIds()).isEqualTo(Set.of(first));

        visit.complete(NOW, null);
        int before = events(visit).size();
        visit.invite(List.of(UUID.randomUUID()));
        assertThat(events(visit)).hasSize(before);
    }

    @Test
    void locationsAreChecked() {
        assertThatThrownBy(() -> new GeoPoint(BigDecimal.valueOf(91), BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeoPoint(BigDecimal.ZERO, BigDecimal.valueOf(-180.5))).isInstanceOf(IllegalArgumentException.class);
    }

    private static Visit visit() {
        return new Visit(UuidV7.next(), UUID.randomUUID(), "Demo", LEAD, START, END);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> events(Visit visit) {
        return List.copyOf((java.util.Collection<Object>) ReflectionTestUtils.invokeMethod(visit, "domainEvents"));
    }

    private static void assertRule(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessRuleViolation.class,
                e -> assertThat(e.code()).isEqualTo(code));
    }
}
