package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** The kind of deal, e.g. new business or renewal. */
@Entity
@Table(name = "opportunity_types")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class OpportunityType extends ReferenceItem {

    protected OpportunityType() {
    }

    public OpportunityType(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
