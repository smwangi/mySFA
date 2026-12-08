package com.samwan.mysfa.identity.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A member of staff (ADR 0010). Admins pre-register users by email; the first time that person
 * signs in, the profile is linked to the identity provider's subject. mySFA stores no
 * passwords. A deactivated user is refused by the API even if the identity provider still
 * accepts them. Only a registration that was never used can be deleted; everyone else is
 * deactivated, so their history stays attributable.
 *
 * <p>References to other modules (department, country, region) and to the manager are ids,
 * checked by the application layer.
 */
@Entity
@Table(name = "users")
public class User extends AggregateRoot {

    public static final int EMAIL_MAX = 254;
    public static final int NAME_MAX = 100;
    public static final int PHONE_MAX = 32;
    public static final int EMPLOYEE_NUMBER_MAX = 40;
    public static final int JOB_TITLE_MAX = 100;
    public static final int PHOTO_URL_MAX = 2048;

    /** The identity provider's {@code sub}; null until the person first signs in. */
    @Column(length = 255)
    private String subject;

    @Column(nullable = false, length = EMAIL_MAX)
    private String email;

    @Column(name = "first_name", nullable = false, length = NAME_MAX)
    private String firstName;

    @Column(name = "middle_name", length = NAME_MAX)
    private String middleName;

    @Column(name = "last_name", length = NAME_MAX)
    private String lastName;

    @Column(length = PHONE_MAX)
    private String phone;

    @Column(name = "employee_number", length = EMPLOYEE_NUMBER_MAX)
    private String employeeNumber;

    @Column(name = "job_title", length = JOB_TITLE_MAX)
    private String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Gender gender;

    @Column(name = "photo_url", length = PHOTO_URL_MAX)
    private String photoUrl;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "country_id")
    private UUID countryId;

    @Column(name = "region_id")
    private UUID regionId;

    @Column(name = "manager_id")
    private UUID managerId;

    @ElementCollection(fetch = FetchType.EAGER) // small, and part of the aggregate's state
    @CollectionTable(name = "user_group_memberships", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "group_id", nullable = false)
    private Set<UUID> groupIds = new HashSet<>();

    /** Whether the user gets alerts about upcoming and overdue activities. */
    @Column(name = "activity_alerts", nullable = false)
    private boolean activityAlerts;

    @Column(nullable = false)
    private boolean active;

    /** Last time the user's token was seen; maintained outside the aggregate's version. */
    @Column(name = "last_seen_at", insertable = false, updatable = false)
    private Instant lastSeenAt;

    protected User() {
    }

    public User(UUID id, String email, String firstName, String middleName, String lastName) {
        super(id);
        this.email = normalizeEmail(email);
        rename(firstName, middleName, lastName);
        this.activityAlerts = true;
        this.active = true;
    }

    public static String normalizeEmail(String email) {
        String value = Codes.requireText(email, "email", EMAIL_MAX).toLowerCase(Locale.ROOT);
        if (!value.contains("@")) {
            throw new IllegalArgumentException("Invalid email: " + email);
        }
        return value;
    }

    /** Links this profile to the identity provider's account on first sign-in. */
    public void linkTo(String newSubject) {
        Objects.requireNonNull(newSubject, "subject");
        if (subject != null && !subject.equals(newSubject)) {
            throw new IllegalStateException("User " + getId() + " is already linked to another account");
        }
        this.subject = newSubject;
    }

    /**
     * Admins may correct the email of a user who has not signed in yet. Once linked, the email
     * belongs to the identity provider and follows it ({@link #syncEmailFromIdentityProvider}).
     */
    public void changeEmail(String newEmail) {
        String normalized = normalizeEmail(newEmail);
        if (normalized.equals(email)) {
            return;
        }
        if (isLinked()) {
            throw new BusinessRuleViolation("email-managed-by-identity-provider",
                    "This user has signed in; their email is managed by the identity provider.");
        }
        this.email = normalized;
    }

    public void syncEmailFromIdentityProvider(String verifiedEmail) {
        this.email = normalizeEmail(verifiedEmail);
    }

    public void rename(String newFirstName, String newMiddleName, String newLastName) {
        this.firstName = Codes.requireText(newFirstName, "firstName", NAME_MAX);
        this.middleName = Codes.optionalText(newMiddleName, "middleName", NAME_MAX);
        this.lastName = Codes.optionalText(newLastName, "lastName", NAME_MAX);
    }

    public void updateContact(String newPhone, String newPhotoUrl) {
        this.phone = Codes.optionalText(newPhone, "phone", PHONE_MAX);
        this.photoUrl = Codes.optionalText(newPhotoUrl, "photoUrl", PHOTO_URL_MAX);
    }

    public void updateEmployment(String newEmployeeNumber, String newJobTitle, UUID newDepartmentId) {
        this.employeeNumber = Codes.optionalText(newEmployeeNumber, "employeeNumber", EMPLOYEE_NUMBER_MAX);
        this.jobTitle = Codes.optionalText(newJobTitle, "jobTitle", JOB_TITLE_MAX);
        this.departmentId = newDepartmentId;
    }

    /** Where the user works; the region, if any, must be in the country (checked by the caller). */
    public void assignTerritory(UUID newCountryId, UUID newRegionId) {
        if (newRegionId != null && newCountryId == null) {
            throw new BusinessRuleViolation("region-without-country", "Set a country before a region.");
        }
        this.countryId = newCountryId;
        this.regionId = newRegionId;
    }

    /** @throws BusinessRuleViolation {@code manager-cycle} if the user would manage themselves */
    public void reportTo(UUID newManagerId) {
        if (getId().equals(newManagerId)) {
            throw new BusinessRuleViolation("manager-cycle", "A user cannot be their own manager.");
        }
        this.managerId = newManagerId;
    }

    public void setGender(Gender newGender) {
        this.gender = newGender;
    }

    public void assignGroups(Set<UUID> newGroupIds) {
        groupIds.clear();
        groupIds.addAll(newGroupIds);
    }

    public void setActivityAlerts(boolean enabled) {
        this.activityAlerts = enabled;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public boolean isLinked() {
        return subject != null;
    }

    public String displayName() {
        return lastName == null ? firstName : firstName + " " + lastName;
    }

    public String subject() { return subject; }
    public String email() { return email; }
    public String firstName() { return firstName; }
    public String middleName() { return middleName; }
    public String lastName() { return lastName; }
    public String phone() { return phone; }
    public String employeeNumber() { return employeeNumber; }
    public String jobTitle() { return jobTitle; }
    public Gender gender() { return gender; }
    public String photoUrl() { return photoUrl; }
    public UUID departmentId() { return departmentId; }
    public UUID countryId() { return countryId; }
    public UUID regionId() { return regionId; }
    public UUID managerId() { return managerId; }
    public Set<UUID> groupIds() { return Set.copyOf(groupIds); }
    public boolean activityAlerts() { return activityAlerts; }
    public boolean isActive() { return active; }
    public Instant lastSeenAt() { return lastSeenAt; }
}
