package com.samwan.mysfa.fieldwork.application;

import com.samwan.mysfa.fieldwork.VisitLookup;
import com.samwan.mysfa.fieldwork.application.VisitService.VisitFilter;
import com.samwan.mysfa.fieldwork.domain.Visit;
import com.samwan.mysfa.fieldwork.domain.VisitRepository;
import com.samwan.mysfa.identity.OwnershipScopes;
import com.samwan.mysfa.shared.security.Permission;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class VisitLookupService implements VisitLookup {

    /** Visits read to find the soonest {@code limit}: the list API pages in id order. */
    private static final int SCAN_LIMIT = 500;

    private final VisitRepository visits;
    private final OwnershipScopes scopes;
    private final VisitService service;

    VisitLookupService(VisitRepository visits, OwnershipScopes scopes, VisitService service) {
        this.visits = visits;
        this.scopes = scopes;
        this.service = service;
    }

    @Override
    public List<VisitInfo> visitsBetween(Instant from, Instant to, int limit) {
        return service.list(new VisitFilter(null, null, null, null, from, to, true), null, SCAN_LIMIT).stream()
                .sorted(Comparator.comparing(Visit::scheduledStart).thenComparing(Visit::getId))
                .limit(limit)
                .map(v -> new VisitInfo(v.getId(), v.accountId(), v.reason(), v.scheduledStart(), v.scheduledEnd(),
                        v.status().name(), v.leadId()))
                .toList();
    }

    @Override
    public Optional<VisitSummary> visibleVisit(UUID visitId) {
        var scope = scopes.current(Permission.FIELDWORK_ACCESS_ALL);
        return visits.findById(visitId)
                .filter(v -> scope.allows(v.leadId()) || v.involves(scope.userId()))
                .map(v -> new VisitSummary(v.getId(), v.accountId(), v.leadId()));
    }
}
