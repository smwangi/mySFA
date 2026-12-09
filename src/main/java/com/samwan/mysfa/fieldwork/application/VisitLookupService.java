package com.samwan.mysfa.fieldwork.application;

import com.samwan.mysfa.fieldwork.VisitLookup;
import com.samwan.mysfa.fieldwork.domain.VisitRepository;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.shared.security.Permission;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class VisitLookupService implements VisitLookup {

    private final VisitRepository visits;
    private final OwnershipScopes scopes;

    VisitLookupService(VisitRepository visits, OwnershipScopes scopes) {
        this.visits = visits;
        this.scopes = scopes;
    }

    @Override
    public Optional<VisitSummary> visibleVisit(UUID visitId) {
        var scope = scopes.current(Permission.FIELDWORK_ACCESS_ALL);
        return visits.findById(visitId)
                .filter(v -> scope.allows(v.leadId()) || v.involves(scope.userId()))
                .map(v -> new VisitSummary(v.getId(), v.accountId(), v.leadId()));
    }
}
