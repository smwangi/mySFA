package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.customers.domain.Account;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Which accounts a caller may see and change (ADR 0011): every account, or those owned by a set
 * of people. Anything outside the scope is reported as not found, so its existence is not leaked.
 *
 * @param userId the caller's own profile id, or null if they have none (e.g. a machine client)
 */
public record CustomerScope(boolean all, Set<UUID> owners, UUID userId) {

    public CustomerScope {
        owners = Set.copyOf(owners);
    }

    public boolean allows(UUID ownerId) {
        return all || (ownerId != null && owners.contains(ownerId));
    }

    /** Accounts inside the scope; null (no restriction) for an unrestricted scope. */
    Specification<Account> accounts() {
        if (all) {
            return null;
        }
        return owners.isEmpty()
                ? (root, query, cb) -> cb.disjunction()
                : (root, query, cb) -> root.get("ownerId").in(owners);
    }
}
