package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.customers.domain.Account;
import com.samwan.mysfa.customers.domain.AccountRepository;
import com.samwan.mysfa.customers.domain.ContactRepository;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.shared.security.Permission;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
                .map(a -> new AccountSummary(a.getId(), a.name(), a.ownerId(), a.countryId(), a.industryId(), a.isActive()));
    }

    @Override
    public Map<UUID, String> accountNames(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        return accounts.findAllByIdIn(Set.copyOf(accountIds)).stream().collect(Collectors.toMap(Account::getId, Account::name));
    }

    @Override
    public boolean isContactOf(UUID contactId, UUID accountId) {
        return contacts.findById(contactId).map(c -> c.accountId().equals(accountId)).orElse(false);
    }
}
