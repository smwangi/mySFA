package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.customers.domain.Account;
import com.samwan.mysfa.customers.domain.AccountRepository;
import com.samwan.mysfa.customers.domain.Contact;
import com.samwan.mysfa.customers.domain.ContactEmail;
import com.samwan.mysfa.customers.domain.ContactPhone;
import com.samwan.mysfa.customers.domain.ContactPoint;
import com.samwan.mysfa.customers.domain.ContactRepository;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class CustomerLookupService implements CustomerLookup {

    private final AccountRepository accounts;
    private final ContactRepository contacts;
    private final OwnershipScopes scopes;

    CustomerLookupService(AccountRepository accounts, ContactRepository contacts, OwnershipScopes scopes) {
        this.accounts = accounts;
        this.contacts = contacts;
        this.scopes = scopes;
    }

    @Override
    public Optional<AccountSummary> visibleAccount(UUID accountId) {
        var scope = scopes.current(Permission.CUSTOMERS_ACCESS_ALL);
        return accounts.findById(accountId)
                .filter(a -> scope.allows(a.ownerId()))
                .map(CustomerLookupService::summary);
    }

    @Override
    public Map<UUID, String> accountNames(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        return accounts.findAllByIdIn(Set.copyOf(accountIds)).stream().collect(Collectors.toMap(Account::getId, Account::name));
    }

    @Override
    public List<AccountSummary> searchAccounts(String nameContains, int limit) {
        var spec = Pages.allOf(scopes.current(Permission.CUSTOMERS_ACCESS_ALL).<Account>restrict("ownerId"),
                Pages.<Account>containsIgnoringCase("name", nameContains));
        Specification<Account> all = spec != null ? spec : (root, q, cb) -> cb.conjunction();
        return accounts.findBy(all, q -> q.sortBy(Sort.by("name", "id")).limit(limit).all()).stream()
                .map(CustomerLookupService::summary).toList();
    }

    @Override
    public List<ContactSummary> contactsOf(UUID accountId) {
        if (visibleAccount(accountId).isEmpty()) {
            return List.of();
        }
        return contacts.findAllByAccountId(accountId).stream().filter(Contact::isActive)
                .sorted(Comparator.comparing(Contact::firstName).thenComparing(c -> c.getId()))
                .map(c -> new ContactSummary(c.getId(), c.firstName(), c.lastName(), c.jobTitle(),
                        c.emails().stream().sorted(PRIMARY_FIRST).map(ContactEmail::address).toList(),
                        c.phones().stream().sorted(PRIMARY_FIRST).map(ContactPhone::number).toList()))
                .toList();
    }

    private static final Comparator<ContactPoint> PRIMARY_FIRST =
            Comparator.comparing((ContactPoint p) -> !p.isPrimary()).thenComparingInt(ContactPoint::position);

    private static AccountSummary summary(Account a) {
        return new AccountSummary(a.getId(), a.name(), a.ownerId(), a.countryId(), a.industryId(), a.isActive());
    }

    @Override
    public boolean isContactOf(UUID contactId, UUID accountId) {
        return contacts.findById(contactId).map(c -> c.accountId().equals(accountId)).orElse(false);
    }
}
