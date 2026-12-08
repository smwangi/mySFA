package com.samwan.mysfa.reference.domain;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A sales region within one country, e.g. "Coast" in Kenya. Its code is unique within the
 * country, and a region never moves to another country.
 */
@Entity
@Table(name = "regions")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Region extends ReferenceItem {

    @Column(name = "country_id", nullable = false, updatable = false)
    private UUID countryId;

    protected Region() {
    }

    /** @throws BusinessRuleViolation {@code country-retired} if the country is not active */
    public Region(UUID id, Country country, String code, String name, String description, boolean active) {
        super(id, code, name, description, active);
        if (!country.isActive()) {
            throw new BusinessRuleViolation("country-retired",
                    "Country " + country.code() + " is retired; activate it before adding regions.");
        }
        this.countryId = country.getId();
    }

    public UUID countryId() {
        return countryId;
    }
}
