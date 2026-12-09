package com.samwan.mysfa.shared.persistence;

import com.samwan.mysfa.shared.domain.AggregateChanged;
import com.samwan.mysfa.shared.domain.AggregateChanged.Change;
import com.samwan.mysfa.shared.domain.AggregateRoot;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.hibernate.Hibernate;
import org.springframework.context.ApplicationEventPublisher;

/**
 * JPA entity listener on every {@link AggregateRoot}: turns inserts, updates and (soft) deletes
 * into {@link AggregateChanged} events. Hibernate creates it through Spring, which injects the
 * publisher.
 */
public class AggregateChangePublisher {

    private final ApplicationEventPublisher events;

    public AggregateChangePublisher(ApplicationEventPublisher events) {
        this.events = events;
    }

    @PostPersist
    void created(AggregateRoot aggregate) {
        publish(aggregate, Change.CREATED);
    }

    @PostUpdate
    void updated(AggregateRoot aggregate) {
        publish(aggregate, Change.UPDATED);
    }

    @PostRemove
    void deleted(AggregateRoot aggregate) {
        publish(aggregate, Change.DELETED);
    }

    private void publish(AggregateRoot aggregate, Change change) {
        events.publishEvent(new AggregateChanged(Hibernate.getClass(aggregate).getSimpleName(), aggregate.getId(),
                aggregate.version(), change));
    }
}
