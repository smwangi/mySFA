package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** A kind of sales activity, e.g. call, meeting or demo. */
@Entity
@Table(name = "activity_types")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class ActivityType extends ReferenceItem {

    protected ActivityType() {
    }

    public ActivityType(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
