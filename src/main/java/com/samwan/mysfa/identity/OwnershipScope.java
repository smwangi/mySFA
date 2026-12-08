package com.samwan.mysfa.identity;

import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Which owned records (accounts, opportunities, sales, ...) a caller may see and change
 * (ADR 0011): all of them, or those owned by a set of people. Records outside the scope are
 * reported as not found, so their existence does not leak.
 *
 * @param userId the caller's own profile id, or null if they have none (e.g. a machine client)
 */
public record OwnershipScope(boolean all, Set<UUID> owners, UUID userId) {

    public OwnershipScope {
        owners = Set.copyOf(owners);
    }

    public boolean allows(UUID ownerId) {
        return all || (ownerId != null && owners.contains(ownerId));
    }

    /** Records whose {@code ownerAttribute} is inside the scope; null (no restriction) for an unrestricted scope. */
    public <T> Specification<T> restrict(String ownerAttribute) {
        if (all) {
            return null;
        }
        return owners.isEmpty()
                ? (root, query, cb) -> cb.disjunction()
                : (root, query, cb) -> root.get(ownerAttribute).in(owners);
    }
}
