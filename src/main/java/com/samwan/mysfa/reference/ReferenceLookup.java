package com.samwan.mysfa.reference;

import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The reference module's published API (ADR 0009): how other modules check the reference items
 * their records point at. Items are referred to by id only.
 */
public interface ReferenceLookup {

    /** The item's state, or empty if it does not exist or was deleted. */
    Optional<ItemState> find(ReferenceList list, UUID id);

    /** The country a region belongs to, or empty if there is no such region. */
    Optional<UUID> countryOfRegion(UUID regionId);

    /** A sales stage's pipeline semantics, or empty if there is no such stage. */
    Optional<SalesStageState> salesStage(UUID stageId);

    /** @param active false when the item is retired: valid on existing records, not for new ones */
    record ItemState(UUID id, String code, boolean active) {}

    /**
     * @param outcome     {@code OPEN}, {@code WON} or {@code LOST}
     * @param probability the default win probability for opportunities that reach the stage
     */
    record SalesStageState(UUID id, String code, String name, boolean active, String outcome, int probability, int position) {}

    /**
     * Checks a reference that a record is about to point at. A newly set reference must exist and
     * be active; an unchanged one is accepted even if retired since, so editing other fields never
     * fails because of it.
     *
     * @param what e.g. "department", used in the rule codes {@code unknown-department} and
     *             {@code department-retired}
     * @throws BusinessRuleViolation if the reference cannot be used
     */
    default void requireUsable(ReferenceList list, UUID newId, UUID currentId, String what) {
        if (newId == null || Objects.equals(newId, currentId)) {
            return;
        }
        String slug = what.toLowerCase(Locale.ROOT).replace(' ', '-');
        ItemState item = find(list, newId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-" + slug, "There is no " + what + " " + newId + "."));
        if (!item.active()) {
            throw new BusinessRuleViolation(slug + "-retired", "The " + what + " " + item.code() + " is retired.");
        }
    }

    /** @throws BusinessRuleViolation {@code unknown-region} or {@code region-not-in-country} */
    default void requireRegionInCountry(UUID regionId, UUID countryId) {
        if (regionId == null) {
            return;
        }
        UUID regionCountry = countryOfRegion(regionId).orElseThrow(() ->
                new BusinessRuleViolation("unknown-region", "There is no region " + regionId + "."));
        if (!regionCountry.equals(countryId)) {
            throw new BusinessRuleViolation("region-not-in-country", "The region is not in the given country.");
        }
    }
}
