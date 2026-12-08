package com.samwan.mysfa.reference.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * One entry of a reference list (ADR 0009).
 *
 * <ul>
 *   <li>{@code code}: a stable machine key such as {@code RETAIL}, unique within its list and
 *       never changed after creation. Integrations match on it, because ids differ between
 *       environments for anything not seeded.</li>
 *   <li>{@code name} and {@code description}: what people see; editable.</li>
 *   <li>{@code active}: an inactive item is retired: still shown on records that use it, but no
 *       longer offered for new ones. Deleting is for mistakes; retiring is the normal way to
 *       stop using a value.</li>
 * </ul>
 *
 * <p>Arguments are validated at the API boundary; the checks here guard against programming
 * errors.
 */
@MappedSuperclass
public abstract class ReferenceItem extends AggregateRoot {

    public static final int CODE_MAX = 40;
    public static final int NAME_MAX = 100;
    public static final int DESCRIPTION_MAX = 500;
    /** Upper-case letters, digits and underscores, starting with a letter. */
    public static final String CODE_PATTERN = "^[A-Z][A-Z0-9_]*$";

    private static final Pattern CODE = Pattern.compile(CODE_PATTERN);

    @Column(nullable = false, updatable = false, length = CODE_MAX)
    private String code;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    @Column(nullable = false)
    private boolean active;

    /** For JPA only. */
    protected ReferenceItem() {
    }

    protected ReferenceItem(UUID id, String code, String name, String description, boolean active) {
        super(id);
        Objects.requireNonNull(code, "code");
        if (code.length() > CODE_MAX || !CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Invalid code: " + code);
        }
        this.code = code;
        rename(name);
        describe(description);
        this.active = active;
    }

    public void rename(String newName) {
        Objects.requireNonNull(newName, "name");
        if (newName.isBlank() || newName.length() > NAME_MAX) {
            throw new IllegalArgumentException("Name must be 1 to " + NAME_MAX + " characters");
        }
        this.name = newName.strip();
    }

    /** @param newDescription null or blank to remove it */
    public void describe(String newDescription) {
        if (newDescription != null && newDescription.length() > DESCRIPTION_MAX) {
            throw new IllegalArgumentException("Description must be at most " + DESCRIPTION_MAX + " characters");
        }
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.strip();
    }

    public void activate() {
        this.active = true;
    }

    public void retire() {
        this.active = false;
    }

    public void setActive(boolean active) {
        if (active) {
            activate();
        } else {
            retire();
        }
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public boolean isActive() {
        return active;
    }
}
