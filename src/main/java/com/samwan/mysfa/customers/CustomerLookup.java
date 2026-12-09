package com.samwan.mysfa.customers;

import java.util.Collection;
import java.util.List;
import java.util.Map;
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

    /**
     * Account names by id, whoever owns them. For messages sent on the system's behalf to people
     * already involved with the account (notifications); not for showing to an arbitrary caller.
     */
    Map<UUID, String> accountNames(Collection<UUID> accountIds);

    /** Accounts the caller can see whose name contains the text (any case), by name. */
    List<AccountSummary> searchAccounts(String nameContains, int limit);

    /** The active contacts of an account the caller can see; empty if they cannot see it. */
    List<ContactSummary> contactsOf(UUID accountId);

    /** Whether the contact exists and belongs to the account. */
    boolean isContactOf(UUID contactId, UUID accountId);

    /** @param emails and phones primary first */
    record ContactSummary(UUID id, String firstName, String lastName, String jobTitle, List<String> emails,
            List<String> phones) {}

    record AccountSummary(UUID id, String name, UUID ownerId, UUID countryId, UUID industryId, boolean active) {}
}
