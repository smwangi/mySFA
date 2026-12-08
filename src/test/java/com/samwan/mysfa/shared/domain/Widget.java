package com.samwan.mysfa.shared.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/** Minimal aggregate used to test {@link AggregateRoot} against a real database. */
@Entity
@Table(name = "kernel_test_widgets")
class Widget extends AggregateRoot {

    record Renamed(UUID widgetId, String from, String to) {}

    @Column(nullable = false, length = 100)
    private String name;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "price_amount")),
            @AttributeOverride(name = "currency", column = @Column(name = "price_currency"))})
    private Money price;

    protected Widget() {
    }

    Widget(UUID id, String name, Money price) {
        super(id);
        this.name = name;
        this.price = price;
    }

    static Widget create(String name, Money price) {
        return new Widget(UuidV7.next(), name, price);
    }

    void rename(String newName) {
        registerEvent(new Renamed(getId(), name, newName));
        this.name = newName;
    }

    String name() {
        return name;
    }

    Money price() {
        return price;
    }
}
