package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.customers.domain.Account;
import com.samwan.mysfa.customers.domain.AccountRepository;
import com.samwan.mysfa.customers.domain.Address;
import com.samwan.mysfa.customers.domain.ContactRepository;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Accounts, within the caller's {@link OwnershipScope} (ADR 0011). */
@Service
@Transactional
public class AccountService {

    /** Everything about an account that can be edited. */
    public record AccountDetails(
            String name, UUID accountTypeId, UUID industryId, UUID ratingId,
            String website, String email, String phone, String description,
            Address physicalAddress, Address postalAddress,
            UUID countryId, UUID regionId, UUID ownerId, boolean active) {}

    /** List filters; null fields do not restrict. {@code name} matches any part, ignoring case. */
    public record AccountFilter(Boolean active, UUID ownerId, UUID accountTypeId, UUID industryId,
            UUID countryId, UUID regionId, String name) {}

    private final AccountRepository accounts;
    private final ContactRepository contacts;
    private final OwnershipScopes scopes;
    private final StaffDirectory directory;
    private final ReferenceLookup references;

    AccountService(AccountRepository accounts, ContactRepository contacts, OwnershipScopes scopes,
            StaffDirectory directory, ReferenceLookup references) {
        this.accounts = accounts;
        this.contacts = contacts;
        this.scopes = scopes;
        this.directory = directory;
        this.references = references;
    }

    @Transactional(readOnly = true)
    public List<Account> list(AccountFilter f, UUID after, int limit) {
        return Pages.after(accounts, Pages.allOf(
                scopes.current(Permission.CUSTOMERS_ACCESS_ALL).restrict("ownerId"),
                Pages.equal("active", f.active()),
                Pages.equal("ownerId", f.ownerId()),
                Pages.equal("accountTypeId", f.accountTypeId()),
                Pages.equal("industryId", f.industryId()),
                Pages.equal("countryId", f.countryId()),
                Pages.equal("regionId", f.regionId()),
                Pages.containsIgnoringCase("name", f.name())), after, limit);
    }

    /** @throws NotFoundException if it does not exist or is outside the caller's scope */
    @Transactional(readOnly = true)
    public Account get(UUID id) {
        return visible(id, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
    }

    /**
     * Creates an account. Without an owner it belongs to the caller; machine clients without a
     * profile create unassigned accounts.
     */
    public Account create(AccountDetails details) {
        OwnershipScope scope = scopes.current(Permission.CUSTOMERS_ACCESS_ALL);
        UUID ownerId = details.ownerId() != null ? details.ownerId() : scope.userId();
        Account account = new Account(UuidV7.next(), details.name(), ownerId);
        checkOwner(scope, ownerId, null);
        apply(account, details, true);
        return accounts.save(account);
    }

    /** {@code edit} checks the caller's precondition and returns the account's new state. */
    public Account update(UUID id, Function<Account, AccountDetails> edit) {
        OwnershipScope scope = scopes.current(Permission.CUSTOMERS_ACCESS_ALL);
        Account account = visible(id, scope);
        AccountDetails details = edit.apply(account);
        if (!Objects.equals(details.ownerId(), account.ownerId())) {
            checkOwner(scope, details.ownerId(), account.ownerId());
            account.reassignTo(details.ownerId());
        }
        apply(account, details, false);
        return accounts.save(account); // publishes the account's events
    }

    /** Soft-deletes the account and its contacts. */
    public void delete(UUID id, Consumer<Account> precondition) {
        Account account = visible(id, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
        precondition.accept(account);
        contacts.findAllByAccountId(id).forEach(contacts::delete);
        accounts.delete(account);
    }

    Account visible(UUID id, OwnershipScope scope) {
        return accounts.findById(id)
                .filter(account -> scope.allows(account.ownerId()))
                .orElseThrow(() -> new NotFoundException("Account", id));
    }

    /**
     * The owner must be an active member of staff inside the caller's scope: reps own accounts
     * themselves, managers can hand them to their team. Only unrestricted callers may leave an
     * account unassigned.
     */
    private void checkOwner(OwnershipScope scope, UUID newOwnerId, UUID currentOwnerId) {
        if (newOwnerId == null) {
            if (!scope.all()) {
                throw new AccessDeniedException("Only administrators can leave an account unassigned.");
            }
            return;
        }
        if (!scope.allows(newOwnerId)) {
            throw new AccessDeniedException("You can only assign accounts to yourself or your team.");
        }
        if (!newOwnerId.equals(currentOwnerId) && !directory.isActiveUser(newOwnerId)) {
            throw new BusinessRuleViolation("unknown-owner", "The owner must be an active user.");
        }
    }

    private void apply(Account account, AccountDetails d, boolean isNew) {
        references.requireUsable(ReferenceList.ACCOUNT_TYPES, d.accountTypeId(), isNew ? null : account.accountTypeId(), "account type");
        references.requireUsable(ReferenceList.INDUSTRIES, d.industryId(), isNew ? null : account.industryId(), "industry");
        references.requireUsable(ReferenceList.ACCOUNT_RATINGS, d.ratingId(), isNew ? null : account.ratingId(), "rating");
        references.requireUsable(ReferenceList.COUNTRIES, d.countryId(), isNew ? null : account.countryId(), "country");
        references.requireUsable(ReferenceList.REGIONS, d.regionId(), isNew ? null : account.regionId(), "region");
        if (isNew || !Objects.equals(d.regionId(), account.regionId()) || !Objects.equals(d.countryId(), account.countryId())) {
            if (d.regionId() != null && d.countryId() == null) {
                throw new BusinessRuleViolation("region-without-country", "Set a country before a region.");
            }
            references.requireRegionInCountry(d.regionId(), d.countryId());
        }
        account.rename(d.name());
        account.classify(d.accountTypeId(), d.industryId(), d.ratingId());
        account.updateContactDetails(d.website(), d.email(), d.phone());
        account.describe(d.description());
        account.relocate(d.physicalAddress(), d.postalAddress());
        account.assignTerritory(d.countryId(), d.regionId());
        account.setActive(d.active());
    }
}
