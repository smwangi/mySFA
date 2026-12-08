package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** The industry an account operates in. */
@Entity
@Table(name = "industries")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Industry extends ReferenceItem {

    protected Industry() {
    }

    public Industry(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
