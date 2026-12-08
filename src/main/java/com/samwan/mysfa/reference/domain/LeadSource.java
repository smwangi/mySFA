package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** Where an opportunity came from, e.g. referral or trade show. */
@Entity
@Table(name = "lead_sources")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class LeadSource extends ReferenceItem {

    protected LeadSource() {
    }

    public LeadSource(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
