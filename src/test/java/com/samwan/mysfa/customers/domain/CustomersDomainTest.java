package com.samwan.mysfa.customers.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.customers.AccountCreated;
import com.samwan.mysfa.customers.AccountReassigned;
import com.samwan.mysfa.customers.domain.Contact.EmailInput;
import com.samwan.mysfa.customers.domain.Contact.PhoneInput;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CustomersDomainTest {

    @Test
    void theFirstEmailIsPrimaryWhenNoneIsMarked() {
        Contact contact = contact();
        contact.replaceEmails(List.of(new EmailInput("A@Example.com", null, false), new EmailInput("b@example.com", ContactPointLabel.HOME, false)));

        assertThat(contact.emails()).extracting(ContactEmail::address).containsExactly("a@example.com", "b@example.com");
        assertThat(contact.emails()).extracting(ContactEmail::isPrimary).containsExactly(true, false);
        assertThat(contact.emails().get(0).label()).isEqualTo(ContactPointLabel.WORK);
    }

    @Test
    void keptAddressesKeepTheirRows() {
        Contact contact = contact();
        contact.replaceEmails(List.of(new EmailInput("a@example.com", null, false), new EmailInput("b@example.com", null, false)));
        UUID bId = contact.emails().get(1).id();

        contact.replaceEmails(List.of(new EmailInput("B@example.com", null, true), new EmailInput("c@example.com", null, false)));

        assertThat(contact.emails()).extracting(ContactEmail::address).containsExactly("b@example.com", "c@example.com");
        assertThat(contact.emails().get(0).id()).isEqualTo(bId);
        assertThat(contact.emails().get(0).isPrimary()).isTrue();
    }

    @Test
    void emailRules() {
        Contact contact = contact();
        assertRule(() -> contact.replaceEmails(List.of(new EmailInput("a@x.com", null, false), new EmailInput("A@X.com", null, false))), "duplicate-email");
        assertRule(() -> contact.replaceEmails(List.of(new EmailInput("a@x.com", null, true), new EmailInput("b@x.com", null, true))), "several-primary-emails");
        assertRule(() -> contact.replaceEmails(IntStream.range(0, 11).mapToObj(i -> new EmailInput(i + "@x.com", null, false)).toList()), "too-many-emails");
    }

    @Test
    void phoneNumbersMatchOnDigits() {
        Contact contact = contact();
        contact.replacePhones(List.of(new PhoneInput("+254 712 345678", ContactPointLabel.MOBILE, false)));
        UUID id = contact.phones().get(0).id();

        contact.replacePhones(List.of(new PhoneInput("+254712-345678", ContactPointLabel.MOBILE, false)));
        assertThat(contact.phones().get(0).id()).isEqualTo(id);
        assertThat(contact.phones().get(0).number()).isEqualTo("+254712-345678");

        assertRule(() -> contact.replacePhones(List.of(new PhoneInput("0712 345678", null, false), new PhoneInput("0712345678", null, false))), "duplicate-phone");
    }

    @Test
    void emptyAddressesAreNull() {
        assertThat(Address.ofNullable(new Address(" ", null, "", null, null))).isNull();
        assertThat(Address.ofNullable(new Address("P.O. Box 1", null, "Nairobi", "Nairobi County", "00100")).county()).isEqualTo("Nairobi County");
    }

    @Test
    void accountsAnnounceCreationAndReassignment() throws Exception {
        UUID rep = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Account account = new Account(UuidV7.next(), "Acme", rep);
        account.reassignTo(rep); // no change, no event
        account.reassignTo(other);

        assertThat(events(account)).containsExactly(
                new AccountCreated(account.getId(), "Acme", rep),
                new AccountReassigned(account.getId(), rep, other));
    }

    private static Contact contact() {
        return new Contact(UuidV7.next(), UUID.randomUUID(), "Jane", "Doe");
    }

    private static void assertRule(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    @SuppressWarnings("unchecked")
    private static Collection<Object> events(Account account) throws Exception {
        Method method = com.samwan.mysfa.shared.domain.AggregateRoot.class.getDeclaredMethod("domainEvents");
        method.setAccessible(true);
        return (Collection<Object>) method.invoke(account);
    }
}
