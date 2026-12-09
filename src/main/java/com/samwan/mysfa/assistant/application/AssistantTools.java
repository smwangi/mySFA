package com.samwan.mysfa.assistant.application;

import com.samwan.mysfa.customers.CustomerLookup;
import com.samwan.mysfa.customers.CustomerLookup.AccountSummary;
import com.samwan.mysfa.customers.CustomerLookup.ContactSummary;
import com.samwan.mysfa.fieldwork.VisitLookup;
import com.samwan.mysfa.fieldwork.VisitLookup.VisitInfo;
import com.samwan.mysfa.fieldwork.VisitPlanner;
import com.samwan.mysfa.fieldwork.VisitPlanner.PlannedVisit;
import com.samwan.mysfa.pipeline.PipelineInsights;
import com.samwan.mysfa.pipeline.PipelineInsights.OpportunitySummary;
import com.samwan.mysfa.pipeline.PipelineInsights.PipelineSummary;
import com.samwan.mysfa.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * What the assistant can do. Every tool runs on the request's thread as the signed-in user, through
 * the modules' published APIs, so it sees and changes only what the user may. Tools that change
 * data are marked {@code requiresConfirmation}: they run only after the user allows them.
 */
@Component
public class AssistantTools {

    static final int MAX_ROWS = 25;

    private final CustomerLookup customers;
    private final PipelineInsights pipeline;
    private final VisitLookup visits;
    private final VisitPlanner planner;
    private final Clock clock;

    AssistantTools(CustomerLookup customers, PipelineInsights pipeline, VisitLookup visits, VisitPlanner planner,
            Clock clock) {
        this.customers = customers;
        this.pipeline = pipeline;
        this.visits = visits;
        this.planner = planner;
        this.clock = clock;
    }

    @Tool(description = "Find the user's accounts (customers) whose name contains the text. Returns ids to use with other tools.")
    public List<AccountSummary> findAccounts(@ToolParam(description = "Part of the account name") String name) {
        return customers.searchAccounts(name, MAX_ROWS);
    }

    @Tool(description = "The contacts (people) at an account, with their emails and phone numbers.")
    public List<ContactSummary> accountContacts(@ToolParam(description = "The account id") UUID accountId) {
        requireAccount(accountId);
        return customers.contactsOf(accountId);
    }

    @Tool(description = "Open opportunities (deals), soonest expected close first; for one account, or all the user can see.")
    public List<OpportunitySummary> openOpportunities(
            @ToolParam(required = false, description = "Only this account's; omit for all") UUID accountId) {
        if (accountId != null) {
            requireAccount(accountId);
        }
        return pipeline.openOpportunities(accountId, MAX_ROWS);
    }

    @Tool(description = """
            Pipeline summary: open opportunities by sales stage (count, amount, probability-weighted amount) and \
            what was won and lost in a period. Amounts are per currency.""")
    public PipelineSummary pipelineSummary(
            @ToolParam(required = false, description = "First day of the period, yyyy-MM-dd; default: first day of this month") LocalDate from,
            @ToolParam(required = false, description = "Last day of the period, yyyy-MM-dd; default: today") LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate start = from != null ? from : today.withDayOfMonth(1);
        LocalDate end = to != null ? to : today;
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("The period ends before it starts.");
        }
        return pipeline.summary(start, end);
    }

    @Tool(description = "Visits the user leads, attends or oversees, by scheduled start, soonest first.")
    public List<VisitInfo> visits(
            @ToolParam(required = false, description = "From this instant (ISO-8601, UTC); default: now") Instant from,
            @ToolParam(required = false, description = "Until this instant (ISO-8601, UTC); default: 7 days after from") Instant to) {
        Instant start = from != null ? from : clock.instant();
        Instant end = to != null ? to : start.plus(Duration.ofDays(7));
        return visits.visitsBetween(start, end, MAX_ROWS);
    }

    @Tool(requiresConfirmation = true, description = "Schedule a visit to an account, led by the user. The user is asked to confirm.")
    public PlannedVisit scheduleVisit(
            @ToolParam(description = "The account id") UUID accountId,
            @ToolParam(description = "Why: a short purpose, e.g. 'Quarterly review'") String reason,
            @ToolParam(description = "Start, ISO-8601 instant in UTC, e.g. 2026-12-10T09:00:00Z") Instant start,
            @ToolParam(description = "End, ISO-8601 instant in UTC, after the start") Instant end) {
        return planner.schedule(accountId, reason, start, end);
    }

    @Tool(requiresConfirmation = true, description = """
            Record a visit that already took place, with its report: it is saved as completed, led by the user. \
            The user is asked to confirm.""")
    public PlannedVisit logCompletedVisit(
            @ToolParam(description = "The account id") UUID accountId,
            @ToolParam(description = "Why: a short purpose") String reason,
            @ToolParam(description = "When it started, ISO-8601 instant in UTC") Instant start,
            @ToolParam(description = "When it ended, ISO-8601 instant in UTC") Instant end,
            @ToolParam(description = "The visit report: what happened, agreed next steps") String report) {
        return planner.logCompleted(accountId, reason, start, end, report);
    }

    private void requireAccount(UUID accountId) {
        if (customers.visibleAccount(accountId).isEmpty()) {
            throw new NotFoundException("Account", accountId);
        }
    }
}
