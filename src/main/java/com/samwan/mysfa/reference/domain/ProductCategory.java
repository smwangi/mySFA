package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/** A grouping of products in the catalog. */
@Entity
@Table(name = "product_categories")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class ProductCategory extends ReferenceItem {

    protected ProductCategory() {
    }

    public ProductCategory(UUID id, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
    }
}
