package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Checks references to the reference module's lists through its published {@link ReferenceLookup}. */
@Component
class ReferenceChecks {

    private final ReferenceLookup lookup;

    ReferenceChecks(ReferenceLookup lookup) {
        this.lookup = lookup;
    }

    /**
     * A newly set reference must exist and be active; an unchanged one is accepted even if it has
     * been retired since, so editing other fields never fails because of it.
     *
     * @param what e.g. "department", used in the rule codes {@code unknown-department}, {@code department-retired}
     */
    void requireUsable(ReferenceList list, UUID newId, UUID currentId, String what) {
        if (newId == null || Objects.equals(newId, currentId)) {
            return;
        }
        String slug = what.toLowerCase(Locale.ROOT);
        var item = lookup.find(list, newId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-" + slug, "There is no " + what + " " + newId + "."));
        if (!item.active()) {
            throw new BusinessRuleViolation(slug + "-retired", "The " + what + " " + item.code() + " is retired.");
        }
    }

    void requireRegionInCountry(UUID regionId, UUID countryId) {
        if (regionId == null) {
            return;
        }
        UUID regionCountry = lookup.countryOfRegion(regionId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-region", "There is no region " + regionId + "."));
        if (!regionCountry.equals(countryId)) {
            throw new BusinessRuleViolation("region-not-in-country", "The region is not in the user's country.");
        }
    }
}
