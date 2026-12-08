package com.samwan.mysfa.reference;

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

    /** @param active false when the item is retired: valid on existing records, not for new ones */
    record ItemState(UUID id, String code, boolean active) {}
}
