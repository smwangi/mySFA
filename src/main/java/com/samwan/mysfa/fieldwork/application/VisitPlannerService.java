package com.samwan.mysfa.fieldwork.application;

import com.samwan.mysfa.fieldwork.VisitPlanner;
import com.samwan.mysfa.fieldwork.application.VisitService.VisitDetails;
import com.samwan.mysfa.fieldwork.domain.Visit;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class VisitPlannerService implements VisitPlanner {

    private final VisitService visits;

    VisitPlannerService(VisitService visits) {
        this.visits = visits;
    }

    @Override
    public PlannedVisit schedule(UUID accountId, String reason, Instant start, Instant end) {
        return planned(visits.schedule(null, accountId, start, end, details(reason)));
    }

    @Override
    public PlannedVisit logCompleted(UUID accountId, String reason, Instant start, Instant end, String report) {
        Visit visit = visits.schedule(null, accountId, start, end, details(reason));
        return planned(visits.complete(visit.getId(), v -> { }, report));
    }

    private static VisitDetails details(String reason) {
        return new VisitDetails(reason, null, null, null, null, null, null, null, true);
    }

    private static PlannedVisit planned(Visit v) {
        return new PlannedVisit(v.getId(), v.accountId(), v.reason(), v.scheduledStart(), v.scheduledEnd(), v.status().name());
    }
}
