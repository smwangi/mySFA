package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.customers.domain.Account;
import com.samwan.mysfa.customers.domain.Contact;
import com.samwan.mysfa.customers.domain.Contact.EmailInput;
import com.samwan.mysfa.customers.domain.Contact.PhoneInput;
import com.samwan.mysfa.customers.domain.ContactRepository;
import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.security.Permission;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Subquery;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contacts: visible and changeable exactly when their account is (ADR 0011). */
@Service
@Transactional
public class ContactService {

    public record ContactDetails(String firstName, String lastName, String jobTitle, UUID contactTypeId,
            List<EmailInput> emails, List<PhoneInput> phones, boolean active) {

        public ContactDetails {
            emails = emails == null ? List.of() : List.copyOf(emails);
            phones = phones == null ? List.of() : List.copyOf(phones);
        }
    }

    private final ContactRepository contacts;
    private final AccountService accounts;
    private final OwnershipScopes scopes;
    private final ReferenceLookup references;
    private final EntityManager entityManager;

    ContactService(ContactRepository contacts, AccountService accounts, OwnershipScopes scopes, ReferenceLookup references,
            EntityManager entityManager) {
        this.contacts = contacts;
        this.accounts = accounts;
        this.scopes = scopes;
        this.references = references;
        this.entityManager = entityManager;
    }

    /**
     * @param accountId only this account's contacts (404 if the account is not visible); null for all
     * @param name      matches any part of the first or last name, ignoring case
     */
    @Transactional(readOnly = true)
    public List<Contact> list(UUID accountId, Boolean active, String name, UUID after, int limit) {
        OwnershipScope scope = scopes.current(Permission.CUSTOMERS_ACCESS_ALL);
        if (accountId != null) {
            accounts.visible(accountId, scope);
        }
        Specification<Contact> byName = Pages.<Contact>containsIgnoringCase("firstName", name);
        if (byName != null) {
            byName = byName.or(Pages.containsIgnoringCase("lastName", name));
        }
        return Pages.after(contacts, Pages.allOf(inScope(scope), Pages.equal("accountId", accountId),
                Pages.equal("active", active), byName), after, limit);
    }

    @Transactional(readOnly = true)
    public Contact get(UUID id) {
        return visible(id, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
    }

    /** @throws NotFoundException if the account is not visible to the caller */
    public Contact create(UUID accountId, ContactDetails details) {
        Account account = accounts.visible(accountId, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
        Contact contact = new Contact(UuidV7.next(), account.getId(), details.firstName(), details.lastName());
        apply(contact, details, true);
        return contacts.save(contact);
    }

    public Contact update(UUID id, Function<Contact, ContactDetails> edit) {
        Contact contact = visible(id, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
        apply(contact, edit.apply(contact), false);
        // Emails and phones are rows of their own; changing only them must still change the
        // contact's version (its ETag), so concurrent edits of the list are detected.
        entityManager.lock(contact, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        entityManager.flush();
        return contact;
    }

    public void delete(UUID id, Consumer<Contact> precondition) {
        Contact contact = visible(id, scopes.current(Permission.CUSTOMERS_ACCESS_ALL));
        precondition.accept(contact);
        contacts.delete(contact);
    }

    private Contact visible(UUID id, OwnershipScope scope) {
        Contact contact = contacts.findById(id).orElseThrow(() -> new NotFoundException("Contact", id));
        try {
            accounts.visible(contact.accountId(), scope);
        } catch (NotFoundException e) {
            throw new NotFoundException("Contact", id);
        }
        return contact;
    }

    private void apply(Contact contact, ContactDetails d, boolean isNew) {
        references.requireUsable(ReferenceList.CONTACT_TYPES, d.contactTypeId(), isNew ? null : contact.contactTypeId(), "contact type");
        contact.rename(d.firstName(), d.lastName());
        contact.describeRole(d.jobTitle(), d.contactTypeId());
        contact.replaceEmails(d.emails());
        contact.replacePhones(d.phones());
        contact.setActive(d.active());
    }

    /** Contacts whose account is in the scope; null for an unrestricted scope. */
    private static Specification<Contact> inScope(OwnershipScope scope) {
        if (scope.all()) {
            return null;
        }
        if (scope.owners().isEmpty()) {
            return (root, query, cb) -> cb.disjunction();
        }
        return (root, query, cb) -> {
            Subquery<UUID> owned = query.subquery(UUID.class);
            var account = owned.from(Account.class);
            owned.select(account.get("id")).where(account.get("ownerId").in(scope.owners()));
            return root.get("accountId").in(owned);
        };
    }
}
