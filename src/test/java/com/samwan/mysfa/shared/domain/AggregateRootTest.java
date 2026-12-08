package com.samwan.mysfa.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.TestcontainersConfiguration;
import com.samwan.mysfa.shared.persistence.JpaAuditingConfig;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** {@link AggregateRoot} on real PostgreSQL: identity, auditing, optimistic locking, domain events. */
@DataJpaTest(properties = {"spring.test.database.replace=none", "spring.jpa.hibernate.ddl-auto=validate"})
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
@RecordApplicationEvents
class AggregateRootTest {

    @Autowired
    WidgetRepository widgets;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Test
    void insertsWithClientAssignedIdAndFillsAuditColumns() {
        Widget widget = Widget.create("Laptop", Money.of("1250.5", "KES"));
        assertThat(widget.isNew()).isTrue();

        widgets.saveAndFlush(widget);
        entityManager.clear();

        Widget stored = widgets.findById(widget.getId()).orElseThrow();
        assertThat(stored.getId()).isEqualTo(widget.getId());
        assertThat(stored.isNew()).isFalse();
        assertThat(stored.version()).isZero();
        assertThat(stored.price()).isEqualTo(Money.of("1250.5000", "KES"));
        assertThat(stored.createdBy()).isEqualTo(JpaAuditingConfig.SYSTEM);
        assertThat(stored.createdAt()).isNotNull();
        assertThat(stored.updatedAt()).isEqualTo(stored.createdAt());
    }

    @Test
    @WithMockUser(username = "rep-42")
    void recordsTheAuthenticatedCallerAsAuthor() {
        Widget widget = widgets.saveAndFlush(Widget.create("Phone", null));

        assertThat(widget.createdBy()).isEqualTo("rep-42");
        assertThat(widget.updatedBy()).isEqualTo("rep-42");
    }

    @Test
    void publishesRegisteredDomainEventsOnSave(ApplicationEvents events) {
        Widget widget = widgets.saveAndFlush(Widget.create("Old name", null));

        widget.rename("New name");
        widgets.save(widget);

        assertThat(events.stream(Widget.Renamed.class))
                .containsExactly(new Widget.Renamed(widget.getId(), "Old name", "New name"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rejectsUpdatesBasedOnAStaleVersion() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        UUID id = tx.execute(s -> widgets.save(Widget.create("Original", null)).getId());
        try {
            Widget staleCopy = widgets.findById(id).orElseThrow(); // detached, version 0

            tx.executeWithoutResult(s -> widgets.findById(id).orElseThrow().rename("Changed by someone else"));
            assertThat(widgets.findById(id).orElseThrow().version()).isEqualTo(1);

            staleCopy.rename("My change");
            assertThatThrownBy(() -> tx.executeWithoutResult(s -> widgets.save(staleCopy)))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        } finally {
            tx.executeWithoutResult(s -> widgets.deleteById(id));
        }
    }

    @Test
    void equalityIsBasedOnIdentity() {
        UUID id = UuidV7.next();
        assertThat(new Widget(id, "a", null)).isEqualTo(new Widget(id, "b", null))
                .hasSameHashCodeAs(new Widget(id, "c", null));
        assertThat(Widget.create("a", null)).isNotEqualTo(Widget.create("a", null));
    }
}
