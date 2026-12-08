package com.samwan.mysfa.catalog.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * Something mySFA sells (ADR 0012). Its product manager and product owner are members of staff;
 * its category comes from reference data. A retired product ({@code active = false}) stays on
 * existing deals but is not offered for new ones.
 */
@Entity
@Table(name = "products")
@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")
public class Product extends AggregateRoot {

    public static final int NAME_MAX = 450;
    public static final int DESCRIPTION_MAX = 2000;
    public static final int SKU_MAX = 64;
    /** Letters, digits and {@code . _ / -}, e.g. {@code SFA-PRO/2026}. */
    public static final String SKU_PATTERN = "^[A-Za-z0-9._/-]+$";

    private static final Pattern SKU = Pattern.compile(SKU_PATTERN);

    /** Stock-keeping unit: the product's code in other systems; unique when set. */
    @Column(length = SKU_MAX)
    private String sku;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "manager_id")
    private UUID managerId;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "launch_date")
    private LocalDate launchDate;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "list_price_amount", precision = 19, scale = Money.SCALE)),
            @AttributeOverride(name = "currency", column = @Column(name = "list_price_currency", length = 3))})
    private Money listPrice;

    @Column(nullable = false)
    private boolean active;

    protected Product() {
    }

    public Product(UUID id, String name) {
        super(id);
        rename(name);
        this.active = true;
    }

    public void rename(String newName) {
        Objects.requireNonNull(newName, "name");
        if (newName.isBlank() || newName.length() > NAME_MAX) {
            throw new IllegalArgumentException("Name must be 1 to " + NAME_MAX + " characters");
        }
        this.name = newName.strip();
    }

    public void identify(String newSku) {
        String value = newSku == null || newSku.isBlank() ? null : newSku.strip();
        if (value != null && (value.length() > SKU_MAX || !SKU.matcher(value).matches())) {
            throw new IllegalArgumentException("Invalid SKU: " + newSku);
        }
        this.sku = value;
    }

    public void describe(String newDescription) {
        if (newDescription != null && newDescription.length() > DESCRIPTION_MAX) {
            throw new IllegalArgumentException("Description must be at most " + DESCRIPTION_MAX + " characters");
        }
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.strip();
    }

    public void categorize(UUID newCategoryId) {
        this.categoryId = newCategoryId;
    }

    public void assignResponsibility(UUID newManagerId, UUID newOwnerId) {
        this.managerId = newManagerId;
        this.ownerId = newOwnerId;
    }

    public void scheduleLaunch(LocalDate newLaunchDate) {
        this.launchDate = newLaunchDate;
    }

    /** @throws BusinessRuleViolation {@code negative-price} */
    public void price(Money newListPrice) {
        if (newListPrice != null && newListPrice.isNegative()) {
            throw new BusinessRuleViolation("negative-price", "A list price cannot be negative.");
        }
        this.listPrice = newListPrice;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public String sku() { return sku; }
    public String name() { return name; }
    public String description() { return description; }
    public UUID categoryId() { return categoryId; }
    public UUID managerId() { return managerId; }
    public UUID ownerId() { return ownerId; }
    public LocalDate launchDate() { return launchDate; }
    public Money listPrice() { return listPrice; }
    public boolean isActive() { return active; }
}
