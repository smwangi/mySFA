package com.samwan.mysfa.customers.application;

import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.Roles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Works out the current caller's {@link CustomerScope}:
 * <ul>
 *   <li>ADMIN, INTEGRATION clients and holders of {@link Permission#CUSTOMERS_ACCESS_ALL}: everything;</li>
 *   <li>SALES_MANAGER: their own accounts and those of everyone who reports to them;</li>
 *   <li>everyone else: their own accounts.</li>
 * </ul>
 */
@Component
class CustomerScopes {

    private final StaffDirectory directory;

    CustomerScopes(StaffDirectory directory) {
        this.directory = directory;
    }

    CustomerScope current() {
        UUID userId = directory.userIdOf(CurrentCaller.subject()).orElse(null);
        if (CurrentCaller.holds(Permission.CUSTOMERS_ACCESS_ALL) || CurrentCaller.hasRole(Roles.INTEGRATION)) {
            return new CustomerScope(true, Set.of(), userId);
        }
        if (userId == null) {
            return new CustomerScope(false, Set.of(), null);
        }
        Set<UUID> owners = new HashSet<>();
        owners.add(userId);
        if (CurrentCaller.hasRole(Roles.SALES_MANAGER)) {
            owners.addAll(directory.reportsOf(userId));
        }
        return new CustomerScope(false, owners, userId);
    }
}
