package com.samwan.mysfa.shared.security;

/**
 * Application roles. They arrive in the access token's {@code roles} claim and become Spring
 * Security authorities with the {@code ROLE_} prefix (see application.yml). See ADR 0003.
 */
public final class Roles {

    /** Configures the system: reference data, users, operations endpoints. */
    public static final String ADMIN = "ADMIN";
    /** Leads a sales team; sees the team's data. */
    public static final String SALES_MANAGER = "SALES_MANAGER";
    /** Field or inside sales rep; sees own data. */
    public static final String SALES_REP = "SALES_REP";
    /** Third-party system using client credentials; no interactive features. */
    public static final String INTEGRATION = "INTEGRATION";

    /** People using the product (excludes machine clients). */
    public static final String[] STAFF = {ADMIN, SALES_MANAGER, SALES_REP};
    /** Every role, human or machine. */
    public static final String[] ALL = {ADMIN, SALES_MANAGER, SALES_REP, INTEGRATION};

    private Roles() {
    }
}
