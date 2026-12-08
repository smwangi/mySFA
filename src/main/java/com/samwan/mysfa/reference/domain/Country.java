package com.samwan.mysfa.reference.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A country from ISO 3166-1. The code is the alpha-2 code ({@code KE}, {@code DE}). Every ISO
 * country is seeded by migration, so the list is fixed: admins rename or retire countries but
 * never create or delete them.
 */
@Entity
@Table(name = "countries")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Country extends ReferenceItem {

    private static final Set<String> ISO_CODES = Set.of(Locale.getISOCountries());

    protected Country() {
    }

    public Country(UUID id, String isoCode, String name, boolean active) {
        super(id, isoCode, name, null, active);
        if (!ISO_CODES.contains(isoCode)) {
            throw new IllegalArgumentException("Not an ISO 3166-1 alpha-2 code: " + isoCode);
        }
    }
}
