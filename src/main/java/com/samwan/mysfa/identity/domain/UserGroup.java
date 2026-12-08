package com.samwan.mysfa.identity.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import com.samwan.mysfa.shared.security.Permission;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A group of users, optionally limited to one country (ADR 0010). Members receive the group's
 * {@link Permission}s and see the navigation shown to it. An inactive group grants nothing.
 * Deleting a group removes it from its members and from navigation (database cascade).
 */
@Entity
@Table(name = "user_groups")
public class UserGroup extends AggregateRoot {

    public static final int NAME_MAX = 100;
    public static final int DESCRIPTION_MAX = 500;

    @Column(nullable = false, updatable = false, length = Codes.MAX)
    private String code;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = DESCRIPTION_MAX)
    private String description;

    /** Null: the group spans all countries. */
    @Column(name = "country_id")
    private UUID countryId;

    @ElementCollection(fetch = FetchType.EAGER) // small, and part of the aggregate's state
    @CollectionTable(name = "user_group_permissions", joinColumns = @JoinColumn(name = "group_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", nullable = false, length = 60)
    private Set<Permission> permissions = new HashSet<>();

    @Column(nullable = false)
    private boolean active;

    protected UserGroup() {
    }

    public UserGroup(UUID id, String code, String name, String description, UUID countryId, Set<Permission> permissions) {
        super(id);
        this.code = Codes.require(code);
        rename(name, description);
        this.countryId = countryId;
        grant(permissions);
        this.active = true;
    }

    public void rename(String newName, String newDescription) {
        this.name = Codes.requireText(newName, "name", NAME_MAX);
        this.description = Codes.optionalText(newDescription, "description", DESCRIPTION_MAX);
    }

    public void limitToCountry(UUID newCountryId) {
        this.countryId = newCountryId;
    }

    /** Replaces the group's permissions. */
    public void grant(Set<Permission> newPermissions) {
        permissions.clear();
        permissions.addAll(newPermissions);
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    /** What members receive: nothing while the group is inactive. */
    public Set<Permission> effectivePermissions() {
        return active && !permissions.isEmpty() ? EnumSet.copyOf(permissions) : EnumSet.noneOf(Permission.class);
    }

    /** Whether a user in {@code userCountryId} may belong to this group. */
    public boolean admits(UUID userCountryId) {
        return countryId == null || countryId.equals(userCountryId);
    }

    public String code() { return code; }
    public String name() { return name; }
    public String description() { return description; }
    public UUID countryId() { return countryId; }
    public Set<Permission> permissions() { return permissions.isEmpty() ? Set.of() : Set.copyOf(permissions); }
    public boolean isActive() { return active; }
}
