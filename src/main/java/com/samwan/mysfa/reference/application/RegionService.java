package com.samwan.mysfa.reference.application;

import com.samwan.mysfa.reference.domain.Country;
import com.samwan.mysfa.reference.domain.Region;
import com.samwan.mysfa.reference.domain.RegionRepository;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/** Regions belong to a country: codes are unique per country, and lists can filter by it. */
@Transactional
public class RegionService extends ReferenceItemService<Region> {

    private final ReferenceItemService<Country> countries;

    public RegionService(RegionRepository repository, ReferenceItemService<Country> countries) {
        super(repository, "Region");
        this.countries = countries;
    }

    /** @param countryId only this country's regions; null for all */
    @Transactional(readOnly = true)
    public List<Region> list(UUID countryId, Boolean active, UUID after, int limit) {
        return list(countryId == null ? null : inCountry(countryId), active, after, limit);
    }

    /** @throws BusinessRuleViolation {@code unknown-country} or {@code country-retired} */
    public Region create(UUID countryId, String code, String name, String description, boolean active) {
        Country country;
        try {
            country = countries.get(countryId);
        } catch (NotFoundException e) {
            throw new BusinessRuleViolation("unknown-country", "Country " + countryId + " does not exist.");
        }
        return create(new Region(UuidV7.next(), country, code, name, description, active));
    }

    @Override
    protected Specification<Region> sameCode(Region region) {
        return super.sameCode(region).and(inCountry(region.countryId()));
    }

    private static Specification<Region> inCountry(UUID countryId) {
        return (root, query, cb) -> cb.equal(root.get("countryId"), countryId);
    }
}
