package com.samwan.mysfa.customers.domain;

import com.samwan.mysfa.customers.AccountCreated;
import com.samwan.mysfa.customers.AccountReassigned;
import com.samwan.mysfa.shared.domain.AggregateRoot;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * An organisation mySFA sells to (ADR 0011). Its owner is the member of staff responsible for
 * it, which also decides who can see it. References to other modules (owner, account type,
 * industry, rating, country, region) are ids, checked by the application layer.
 */
@Entity
@Table(name = "accounts")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Account extends AggregateRoot {

    public static final int NAME_MAX = 200;
    public static final int WEBSITE_MAX = 255;
    public static final int EMAIL_MAX = 254;
    public static final int PHONE_MAX = 32;
    public static final int DESCRIPTION_MAX = 2000;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(name = "account_type_id")
    private UUID accountTypeId;

    @Column(name = "industry_id")
    private UUID industryId;

    @Column(name = "rating_id")
    private UUID ratingId;

    @Column(length = WEBSITE_MAX)
    private String website;

    @Column(length = EMAIL_MAX)
    private String email;

    @Column(length = PHONE_MAX)
    private String phone;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "line1", column = @Column(name = "physical_line1", length = Address.LINE_MAX)),
            @AttributeOverride(name = "line2", column = @Column(name = "physical_line2", length = Address.LINE_MAX)),
            @AttributeOverride(name = "city", column = @Column(name = "physical_city", length = Address.CITY_MAX)),
            @AttributeOverride(name = "county", column = @Column(name = "physical_county", length = Address.COUNTY_MAX)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "physical_postal_code", length = Address.POSTAL_CODE_MAX))})
    private Address physicalAddress;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "line1", column = @Column(name = "postal_line1", length = Address.LINE_MAX)),
            @AttributeOverride(name = "line2", column = @Column(name = "postal_line2", length = Address.LINE_MAX)),
            @AttributeOverride(name = "city", column = @Column(name = "postal_city", length = Address.CITY_MAX)),
            @AttributeOverride(name = "county", column = @Column(name = "postal_county", length = Address.COUNTY_MAX)),
            @AttributeOverride(name = "postalCode", column = @Column(name = "postal_postal_code", length = Address.POSTAL_CODE_MAX))})
    private Address postalAddress;

    @Column(name = "country_id")
    private UUID countryId;

    @Column(name = "region_id")
    private UUID regionId;

    /** The member of staff responsible; null while unassigned (e.g. created by an integration). */
    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(nullable = false)
    private boolean active;

    protected Account() {
    }

    public Account(UUID id, String name, UUID ownerId) {
        super(id);
        rename(name);
        this.ownerId = ownerId;
        this.active = true;
        registerEvent(new AccountCreated(id, this.name, ownerId));
    }

    public void rename(String newName) {
        this.name = Texts.required(newName, "name", NAME_MAX);
    }

    public void classify(UUID newAccountTypeId, UUID newIndustryId, UUID newRatingId) {
        this.accountTypeId = newAccountTypeId;
        this.industryId = newIndustryId;
        this.ratingId = newRatingId;
    }

    public void updateContactDetails(String newWebsite, String newEmail, String newPhone) {
        this.website = Texts.optional(newWebsite, "website", WEBSITE_MAX);
        this.email = Texts.optional(newEmail, "email", EMAIL_MAX);
        this.phone = Texts.optional(newPhone, "phone", PHONE_MAX);
    }

    public void describe(String newDescription) {
        this.description = Texts.optional(newDescription, "description", DESCRIPTION_MAX);
    }

    public void relocate(Address newPhysical, Address newPostal) {
        this.physicalAddress = Address.ofNullable(newPhysical);
        this.postalAddress = Address.ofNullable(newPostal);
    }

    /** The region, if any, must be in the country (checked by the caller against reference data). */
    public void assignTerritory(UUID newCountryId, UUID newRegionId) {
        if (newRegionId != null && newCountryId == null) {
            throw new IllegalArgumentException("A region needs a country");
        }
        this.countryId = newCountryId;
        this.regionId = newRegionId;
    }

    public void reassignTo(UUID newOwnerId) {
        if (Objects.equals(ownerId, newOwnerId)) {
            return;
        }
        registerEvent(new AccountReassigned(getId(), ownerId, newOwnerId));
        this.ownerId = newOwnerId;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public String name() { return name; }
    public UUID accountTypeId() { return accountTypeId; }
    public UUID industryId() { return industryId; }
    public UUID ratingId() { return ratingId; }
    public String website() { return website; }
    public String email() { return email; }
    public String phone() { return phone; }
    public String description() { return description; }
    public Address physicalAddress() { return physicalAddress; }
    public Address postalAddress() { return postalAddress; }
    public UUID countryId() { return countryId; }
    public UUID regionId() { return regionId; }
    public UUID ownerId() { return ownerId; }
    public boolean isActive() { return active; }
}
