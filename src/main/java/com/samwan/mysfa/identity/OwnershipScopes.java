package com.samwan.mysfa.identity;

import com.samwan.mysfa.shared.security.Permission;

/**
 * Works out the current caller's {@link OwnershipScope} (ADR 0011):
 * <ul>
 *   <li>ADMIN, INTEGRATION clients and holders of the module's "access all" permission: everything;</li>
 *   <li>SALES_MANAGER: their own records and those of everyone who reports to them;</li>
 *   <li>everyone else: their own records.</li>
 * </ul>
 */
public interface OwnershipScopes {

    OwnershipScope current(Permission accessAll);
}
