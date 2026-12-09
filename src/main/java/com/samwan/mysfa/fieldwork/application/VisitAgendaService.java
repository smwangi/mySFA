package com.samwan.mysfa.fieldwork.application;

import com.samwan.mysfa.fieldwork.VisitAgenda;
import com.samwan.mysfa.fieldwork.domain.Visit;
import com.samwan.mysfa.fieldwork.domain.VisitRepository;
import com.samwan.mysfa.fieldwork.domain.VisitStatus;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class VisitAgendaService implements VisitAgenda {

    private static final Set<VisitStatus> OPEN = Set.of(VisitStatus.SCHEDULED, VisitStatus.IN_PROGRESS);

    private final VisitRepository visits;

    VisitAgendaService(VisitRepository visits) {
        this.visits = visits;
    }

    @Override
    public List<AgendaItem> startingBetween(Instant from, Instant to) {
        return visits.findStartingBetween(Set.of(VisitStatus.SCHEDULED), from, to).stream().map(VisitAgendaService::item).toList();
    }

    @Override
    public List<AgendaItem> endedUnfinishedBetween(Instant from, Instant to) {
        return visits.findEndingBetween(OPEN, from, to).stream().map(VisitAgendaService::item).toList();
    }

    private static AgendaItem item(Visit v) {
        return new AgendaItem(v.getId(), v.accountId(), v.reason(), v.scheduledStart(), v.scheduledEnd(), v.leadId(),
                v.attendeeIds());
    }
}
