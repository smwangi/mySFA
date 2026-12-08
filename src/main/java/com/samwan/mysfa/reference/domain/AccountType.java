package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** What kind of relationship an account represents, e.g. customer, prospect or partner. */
@Entity
@Table(name = "account_types")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class AccountType extends ReferenceItem {

    protected AccountType() {
    }

    public AccountType(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
