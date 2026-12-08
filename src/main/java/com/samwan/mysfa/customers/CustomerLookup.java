package com.samwan.mysfa.customers;

import java.util.Optional;
import java.util.UUID;

/**
 * The customers module's published API: what other modules (pipeline, fieldwork) may know about
 * accounts and contacts. Lookups respect the current caller's scope (ADR 0011): an account the
 * caller cannot see is reported as absent.
 */
public interface CustomerLookup {

    /** The account, if it exists and the caller can see it. */
    Optional<AccountSummary> visibleAccount(UUID accountId);

    /** Whether the contact exists and belongs to the account. */
    boolean isContactOf(UUID contactId, UUID accountId);

    record AccountSummary(UUID id, String name, UUID ownerId, UUID countryId, UUID industryId, boolean active) {}
}
