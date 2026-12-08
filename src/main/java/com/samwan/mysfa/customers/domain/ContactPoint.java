package com.samwan.mysfa.customers.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.util.UUID;

/**
 * An email address or phone number of a {@link Contact}: one row each, replacing the legacy
 * comma-packed strings. Part of the contact aggregate; changed only through it.
 */
@MappedSuperclass
public abstract class ContactPoint {

    @Id
    private UUID id;

    /** Lets Hibernate tell new rows from existing ones, since ids are assigned up front. */
    @Version
    private Long version;

    /** Eager because Hibernate cannot proxy a soft-deletable entity; the contact is loaded anyway. */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "contact_id", nullable = false, updatable = false)
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContactPointLabel label;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(nullable = false)
    private int position;

    protected ContactPoint() {
    }

    protected ContactPoint(UUID id, Contact contact) {
        this.id = id;
        this.contact = contact;
    }

    void update(ContactPointLabel newLabel, boolean newPrimary, int newPosition) {
        this.label = newLabel == null ? ContactPointLabel.WORK : newLabel;
        this.primary = newPrimary;
        this.position = newPosition;
    }

    public UUID id() { return id; }
    public ContactPointLabel label() { return label; }
    public boolean isPrimary() { return primary; }
    public int position() { return position; }
}
