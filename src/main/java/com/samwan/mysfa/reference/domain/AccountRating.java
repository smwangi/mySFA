package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** How promising an account is, e.g. hot, warm or cold. */
@Entity
@Table(name = "account_ratings")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class AccountRating extends ReferenceItem {

    protected AccountRating() {
    }

    public AccountRating(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
