package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.OwnershipScope;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.identity.StaffDirectory;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import com.samwan.mysfa.shared.security.Roles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class OwnershipScopeService implements OwnershipScopes {

    private final StaffDirectory directory;

    OwnershipScopeService(StaffDirectory directory) {
        this.directory = directory;
    }

    @Override
    public OwnershipScope current(Permission accessAll) {
        UUID userId = directory.userIdOf(CurrentCaller.subject()).orElse(null);
        if (CurrentCaller.holds(accessAll) || CurrentCaller.hasRole(Roles.INTEGRATION)) {
            return new OwnershipScope(true, Set.of(), userId);
        }
        if (userId == null) {
            return new OwnershipScope(false, Set.of(), null);
        }
        Set<UUID> owners = new HashSet<>();
        owners.add(userId);
        if (CurrentCaller.hasRole(Roles.SALES_MANAGER)) {
            owners.addAll(directory.reportsOf(userId));
        }
        return new OwnershipScope(false, owners, userId);
    }
}
