package com.samwan.mysfa.customers.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.UuidV7;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * A person at an {@link Account} (ADR 0011). Emails and phone numbers are rows of their own, each
 * with a label and at most one primary per kind; when none is marked primary, the first is.
 */
@Entity
@Table(name = "contacts")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Contact extends AggregateRoot {

    public static final int NAME_MAX = 100;
    public static final int JOB_TITLE_MAX = 100;
    public static final int MAX_POINTS = 10;

    /** An email address as entered, with its label and whether it is the primary one. */
    public record EmailInput(String address, ContactPointLabel label, boolean primary) {}

    /** A phone number as entered, with its label and whether it is the primary one. */
    public record PhoneInput(String number, ContactPointLabel label, boolean primary) {}

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "first_name", nullable = false, length = NAME_MAX)
    private String firstName;

    @Column(name = "last_name", length = NAME_MAX)
    private String lastName;

    @Column(name = "job_title", length = JOB_TITLE_MAX)
    private String jobTitle;

    @Column(name = "contact_type_id")
    private UUID contactTypeId;

    @Column(nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "contact", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @OrderBy("position")
    private List<ContactEmail> emails = new ArrayList<>();

    @OneToMany(mappedBy = "contact", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @OrderBy("position")
    private List<ContactPhone> phones = new ArrayList<>();

    protected Contact() {
    }

    public Contact(UUID id, UUID accountId, String firstName, String lastName) {
        super(id);
        this.accountId = Objects.requireNonNull(accountId, "accountId");
        rename(firstName, lastName);
        this.active = true;
    }

    public void rename(String newFirstName, String newLastName) {
        this.firstName = Texts.required(newFirstName, "firstName", NAME_MAX);
        this.lastName = Texts.optional(newLastName, "lastName", NAME_MAX);
    }

    public void describeRole(String newJobTitle, UUID newContactTypeId) {
        this.jobTitle = Texts.optional(newJobTitle, "jobTitle", JOB_TITLE_MAX);
        this.contactTypeId = newContactTypeId;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    /**
     * Replaces the email addresses. Addresses that stay keep their row (and id); the others are
     * removed or added.
     *
     * @throws BusinessRuleViolation {@code duplicate-email}, {@code several-primary-emails} or
     *         {@code too-many-emails}
     */
    public void replaceEmails(List<EmailInput> inputs) {
        checkPoints(inputs.size(), inputs.stream().filter(EmailInput::primary).count(), "email");
        Map<String, ContactEmail> current = index(emails, ContactEmail::address);
        List<ContactEmail> next = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (EmailInput input : inputs) {
            String key = ContactEmail.normalize(input.address());
            if (!seen.add(key)) {
                throw new BusinessRuleViolation("duplicate-email", "The email " + key + " is listed twice.");
            }
            ContactEmail email = current.remove(key);
            next.add(email != null ? email : new ContactEmail(UuidV7.next(), this, key));
        }
        applyOrder(next, inputs.stream().map(i -> new Meta(i.label(), i.primary())).toList());
        emails.retainAll(next);
        next.stream().filter(e -> !emails.contains(e)).forEach(emails::add);
        emails.sort((a, b) -> Integer.compare(a.position(), b.position()));
    }

    /**
     * Replaces the phone numbers; numbers are the same when their digits are.
     *
     * @throws BusinessRuleViolation {@code duplicate-phone}, {@code several-primary-phones} or
     *         {@code too-many-phones}
     */
    public void replacePhones(List<PhoneInput> inputs) {
        checkPoints(inputs.size(), inputs.stream().filter(PhoneInput::primary).count(), "phone");
        Map<String, ContactPhone> current = index(phones, p -> ContactPhone.key(p.number()));
        List<ContactPhone> next = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (PhoneInput input : inputs) {
            String key = ContactPhone.key(Texts.required(input.number(), "phone", ContactPhone.NUMBER_MAX));
            if (!seen.add(key)) {
                throw new BusinessRuleViolation("duplicate-phone", "The number " + input.number() + " is listed twice.");
            }
            ContactPhone phone = current.remove(key);
            if (phone == null) {
                phone = new ContactPhone(UuidV7.next(), this, input.number());
            } else {
                phone.renumber(input.number());
            }
            next.add(phone);
        }
        applyOrder(next, inputs.stream().map(i -> new Meta(i.label(), i.primary())).toList());
        phones.retainAll(next);
        next.stream().filter(p -> !phones.contains(p)).forEach(phones::add);
        phones.sort((a, b) -> Integer.compare(a.position(), b.position()));
    }

    private record Meta(ContactPointLabel label, boolean primary) {}

    private static void checkPoints(int count, long primaries, String kind) {
        if (count > MAX_POINTS) {
            throw new BusinessRuleViolation("too-many-" + kind + "s", "A contact can have at most " + MAX_POINTS + " " + kind + "s.");
        }
        if (primaries > 1) {
            throw new BusinessRuleViolation("several-primary-" + kind + "s", "Only one " + kind + " can be primary.");
        }
    }

    /** Positions follow the input order; the first point is primary when none is marked. */
    private static void applyOrder(List<? extends ContactPoint> points, List<Meta> meta) {
        boolean anyPrimary = meta.stream().anyMatch(Meta::primary);
        for (int i = 0; i < points.size(); i++) {
            points.get(i).update(meta.get(i).label(), meta.get(i).primary() || (!anyPrimary && i == 0), i + 1);
        }
    }

    private static <P> Map<String, P> index(List<P> points, Function<P, String> key) {
        Map<String, P> map = new HashMap<>();
        points.forEach(p -> map.put(key.apply(p), p));
        return map;
    }

    public UUID accountId() { return accountId; }
    public String firstName() { return firstName; }
    public String lastName() { return lastName; }
    public String jobTitle() { return jobTitle; }
    public UUID contactTypeId() { return contactTypeId; }
    public boolean isActive() { return active; }
    public List<ContactEmail> emails() { return List.copyOf(emails); }
    public List<ContactPhone> phones() { return List.copyOf(phones); }
}
