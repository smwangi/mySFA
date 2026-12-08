package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** How a customer visit happens, e.g. in person or by video call. */
@Entity
@Table(name = "visit_modes")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class VisitMode extends ReferenceItem {

    protected VisitMode() {
    }

    public VisitMode(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
