package com.samwan.mysfa.shared.security;

import java.util.Locale;

/**
 * Fine-grained permissions that mySFA user groups grant (ADR 0010). They extend what the
 * identity provider's roles allow: a holder becomes an authority named {@code PERM_<NAME>}.
 * The catalog is shared vocabulary, so every module can protect its endpoints with it.
 * Names are stored in the database: never rename one, only add or deprecate.
 */
public enum Permission {

    REFERENCE_DATA_MANAGE("Create, change and delete reference data"),
    USERS_MANAGE("Register users, edit their profiles and manage user groups"),
    NAVIGATION_MANAGE("Manage navigation modules and menus"),
    CUSTOMERS_ACCESS_ALL("See and change every account and contact, whoever owns them"),
    CATALOG_MANAGE("Create, change and retire products"),
    PIPELINE_ACCESS_ALL("See and change every opportunity and sale, whoever owns them"),
    TARGETS_MANAGE("Set sales targets (quotas)"),
    FIELDWORK_ACCESS_ALL("See and change every visit, whoever leads it"),
    AUDIT_READ("Read the audit log"),
    NOTIFICATIONS_MANAGE("See outgoing email and its delivery attempts, and retry failed messages"),
    INTEGRATIONS_MANAGE("Register machine clients and manage every client's webhooks");

    public static final String AUTHORITY_PREFIX = "PERM_";

    private final String description;

    Permission(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }

    /** The Spring Security authority, e.g. {@code PERM_USERS_MANAGE}. */
    public String authority() {
        return AUTHORITY_PREFIX + name();
    }

    /** e.g. {@code users-manage}, for display. */
    public String slug() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
