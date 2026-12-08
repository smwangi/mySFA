package com.samwan.mysfa.identity.domain;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * An entry inside a {@link NavigationModule}, e.g. "Accounts" under "Customers". It is shown only
 * when its module is, and can narrow visibility further with its own groups.
 */
@Entity
@Table(name = "navigation_menus")
public class NavigationMenu extends AggregateRoot {

    @Column(name = "module_id", nullable = false, updatable = false)
    private UUID moduleId;

    @Column(nullable = false, updatable = false, length = Codes.MAX)
    private String code;

    @Column(nullable = false, length = NavigationModule.NAME_MAX)
    private String name;

    @Column(nullable = false, length = NavigationModule.PATH_MAX)
    private String path;

    @Column(nullable = false)
    private int position;

    @ElementCollection(fetch = FetchType.EAGER) // small, and part of the aggregate's state
    @CollectionTable(name = "navigation_menu_groups", joinColumns = @JoinColumn(name = "menu_id"))
    @Column(name = "group_id", nullable = false)
    private Set<UUID> visibleToGroupIds = new HashSet<>();

    @Column(nullable = false)
    private boolean active;

    protected NavigationMenu() {
    }

    public NavigationMenu(UUID id, UUID moduleId, String code, String name, String path, int position) {
        super(id);
        this.moduleId = Objects.requireNonNull(moduleId, "moduleId");
        this.code = Codes.require(code);
        change(name, path, position);
        this.active = true;
    }

    public void change(String newName, String newPath, int newPosition) {
        this.name = Codes.requireText(newName, "name", NavigationModule.NAME_MAX);
        this.path = NavigationModule.checkPath(newPath);
        if (newPosition < 1) {
            throw new IllegalArgumentException("Position must be at least 1");
        }
        this.position = newPosition;
    }

    /** Empty: everyone who sees the module. */
    public void showTo(Set<UUID> groupIds) {
        visibleToGroupIds.clear();
        visibleToGroupIds.addAll(groupIds);
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    public boolean isVisibleTo(Set<UUID> memberOf) {
        return active && Visibility.visibleTo(visibleToGroupIds, memberOf);
    }

    public UUID moduleId() { return moduleId; }
    public String code() { return code; }
    public String name() { return name; }
    public String path() { return path; }
    public int position() { return position; }
    public Set<UUID> visibleToGroupIds() { return Set.copyOf(visibleToGroupIds); }
    public boolean isActive() { return active; }
}
