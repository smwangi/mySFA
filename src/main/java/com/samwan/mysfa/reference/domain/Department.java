package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** An internal department that staff belong to. */
@Entity
@Table(name = "departments")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Department extends ReferenceItem {

    protected Department() {
    }

    public Department(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
