package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** The role a contact plays at an account, e.g. decision maker or influencer. */
@Entity
@Table(name = "contact_types")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class ContactType extends ReferenceItem {

    protected ContactType() {
    }

    public ContactType(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
