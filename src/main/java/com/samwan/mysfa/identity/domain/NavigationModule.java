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
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A top-level section of the app's navigation, e.g. "Customers" (ADR 0010). Clients render the
 * modules and their {@link NavigationMenu}s that {@code GET /api/v1/me/navigation} returns.
 * Navigation decides what is shown, never what is allowed: every endpoint checks access itself.
 */
@Entity
@Table(name = "navigation_modules")
public class NavigationModule extends AggregateRoot {

    public static final int NAME_MAX = 100;
    public static final int ICON_MAX = 40;
    public static final int PATH_MAX = 200;
    /** A client route such as {@code /customers/accounts}. */
    public static final String PATH_PATTERN = "^/[A-Za-z0-9/_.:-]*$";
    /** An icon name from the client's icon set, e.g. {@code map-pin}. */
    public static final String ICON_PATTERN = "^[a-z0-9-]+$";

    private static final Pattern PATH = Pattern.compile(PATH_PATTERN);
    private static final Pattern ICON = Pattern.compile(ICON_PATTERN);

    @Column(nullable = false, updatable = false, length = Codes.MAX)
    private String code;

    @Column(nullable = false, length = NAME_MAX)
    private String name;

    @Column(length = ICON_MAX)
    private String icon;

    @Column(nullable = false, length = PATH_MAX)
    private String path;

    @Column(nullable = false)
    private int position;

    /** Null: shown in every country. */
    @Column(name = "country_id")
    private UUID countryId;

    @ElementCollection(fetch = FetchType.EAGER) // small, and part of the aggregate's state
    @CollectionTable(name = "navigation_module_groups", joinColumns = @JoinColumn(name = "module_id"))
    @Column(name = "group_id", nullable = false)
    private Set<UUID> visibleToGroupIds = new HashSet<>();

    @Column(nullable = false)
    private boolean active;

    protected NavigationModule() {
    }

    public NavigationModule(UUID id, String code, String name, String icon, String path, int position) {
        super(id);
        this.code = Codes.require(code);
        change(name, icon, path, position);
        this.active = true;
    }

    public void change(String newName, String newIcon, String newPath, int newPosition) {
        this.name = Codes.requireText(newName, "name", NAME_MAX);
        this.icon = checkIcon(newIcon);
        this.path = checkPath(newPath);
        if (newPosition < 1) {
            throw new IllegalArgumentException("Position must be at least 1");
        }
        this.position = newPosition;
    }

    public void limitToCountry(UUID newCountryId) {
        this.countryId = newCountryId;
    }

    /** Empty: visible to everyone. */
    public void showTo(Set<UUID> groupIds) {
        visibleToGroupIds.clear();
        visibleToGroupIds.addAll(groupIds);
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    /** Whether a user with these groups, working in this country, sees the module. */
    public boolean isVisibleTo(Set<UUID> memberOf, UUID userCountryId) {
        return active && (countryId == null || countryId.equals(userCountryId))
                && Visibility.visibleTo(visibleToGroupIds, memberOf);
    }

    static String checkPath(String path) {
        String value = Codes.requireText(path, "path", PATH_MAX);
        if (!PATH.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid path: " + path);
        }
        return value;
    }

    private static String checkIcon(String icon) {
        String value = Codes.optionalText(icon, "icon", ICON_MAX);
        if (value != null && !ICON.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid icon: " + icon);
        }
        return value;
    }

    public String code() { return code; }
    public String name() { return name; }
    public String icon() { return icon; }
    public String path() { return path; }
    public int position() { return position; }
    public UUID countryId() { return countryId; }
    public Set<UUID> visibleToGroupIds() { return Set.copyOf(visibleToGroupIds); }
    public boolean isActive() { return active; }
}
