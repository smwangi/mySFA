package com.samwan.mysfa.fieldwork.api;

import static com.samwan.mysfa.fieldwork.domain.Visit.CANCEL_REASON_MAX;
import static com.samwan.mysfa.fieldwork.domain.Visit.DESCRIPTION_MAX;
import static com.samwan.mysfa.fieldwork.domain.Visit.NOTES_MAX;
import static com.samwan.mysfa.fieldwork.domain.Visit.REASON_MAX;

import com.samwan.mysfa.fieldwork.application.VisitService;
import com.samwan.mysfa.fieldwork.application.VisitService.Change;
import com.samwan.mysfa.fieldwork.application.VisitService.VisitDetails;
import com.samwan.mysfa.fieldwork.application.VisitService.VisitFilter;
import com.samwan.mysfa.fieldwork.domain.GeoPoint;
import com.samwan.mysfa.fieldwork.domain.Postponement;
import com.samwan.mysfa.fieldwork.domain.Visit;
import com.samwan.mysfa.fieldwork.domain.VisitStatus;
import com.samwan.mysfa.shared.api.ChangeCursor;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Visits to customer accounts (ADR 0014). The schedule and status change only through the
 * {@code check-in}, {@code complete}, {@code postponements} and {@code cancel} commands.
 * {@code GET /changes} is the mobile app's sync feed.
 */
@RestController
@RequestMapping("/api/v1/visits")
@Tag(name = "Visits", description = "Field visits to accounts: those the caller leads, their team's, and those they attend.")
public class VisitController {

    public record LocationDto(
            @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {

        static LocationDto of(GeoPoint p) {
            return p == null ? null : new LocationDto(p.latitude(), p.longitude());
        }

        GeoPoint toDomain() {
            return new GeoPoint(latitude, longitude);
        }
    }

    /**
     * @param version    the ETag value, for clients that sync lists and later send {@code If-Match}
     * @param postponed  whether it was ever postponed (legacy {@code ispostphoned})
     */
    public record VisitResponse(UUID id, long version, UUID accountId, String reason, String description, String notes,
            UUID activityTypeId, UUID visitModeId, UUID leadId, Set<UUID> attendeeIds, Set<UUID> contactIds,
            Instant scheduledStart, Instant scheduledEnd, VisitStatus status, boolean postponed, int postponements,
            Instant checkedInAt, LocationDto checkInLocation, Instant completedAt, Instant cancelledAt,
            String cancelReason, boolean active, Instant createdAt, String createdBy, Instant updatedAt) {

        static VisitResponse of(Visit v) {
            return new VisitResponse(v.getId(), v.version(), v.accountId(), v.reason(), v.description(), v.notes(),
                    v.activityTypeId(), v.visitModeId(), v.leadId(), v.attendeeIds(), v.contactIds(), v.scheduledStart(),
                    v.scheduledEnd(), v.status(), v.postponements() > 0, v.postponements(), v.checkedInAt(),
                    LocationDto.of(v.checkInLocation()), v.completedAt(), v.cancelledAt(), v.cancelReason(), v.isActive(),
                    v.createdAt(), v.createdBy(), v.updatedAt());
        }
    }

    public record ScheduleVisitRequest(
            @Schema(description = "A UUIDv7 chosen by the client, e.g. a mobile app working offline; generated if absent")
            UUID id,
            @NotNull UUID accountId,
            @NotBlank @Size(max = REASON_MAX) String reason,
            @Size(max = DESCRIPTION_MAX) String description,
            @Size(max = NOTES_MAX) String notes,
            UUID activityTypeId, UUID visitModeId,
            @NotNull Instant scheduledStart,
            @Schema(description = "After the start") @NotNull Instant scheduledEnd,
            @Schema(description = "Defaults to the caller") UUID leadId,
            @Schema(description = "Other staff taking part") Set<UUID> attendeeIds,
            @Schema(description = "The account's contacts taking part") Set<UUID> contactIds,
            @Schema(description = "Defaults to true") Boolean active) {

        @AssertTrue(message = "must be a version 7 UUID")
        @Schema(hidden = true)
        public boolean isIdTimeOrdered() {
            return id == null || id.version() == 7;
        }

        VisitDetails details() {
            return new VisitDetails(reason, description, notes, activityTypeId, visitModeId, leadId, attendeeIds,
                    contactIds, active == null || active);
        }
    }

    /** The editable fields: the document a {@code PATCH} merges into. */
    public record VisitDocument(
            @NotBlank @Size(max = REASON_MAX) String reason,
            @Size(max = DESCRIPTION_MAX) String description,
            @Size(max = NOTES_MAX) String notes,
            UUID activityTypeId, UUID visitModeId,
            UUID leadId,
            Set<UUID> attendeeIds,
            Set<UUID> contactIds,
            @NotNull Boolean active) {

        static VisitDocument of(Visit v) {
            return new VisitDocument(v.reason(), v.description(), v.notes(), v.activityTypeId(), v.visitModeId(),
                    v.leadId(), v.attendeeIds(), v.contactIds(), v.isActive());
        }

        VisitDetails details() {
            return new VisitDetails(reason, description, notes, activityTypeId, visitModeId, leadId, attendeeIds,
                    contactIds, active);
        }
    }

    public record CheckInRequest(@Schema(description = "Where, if the device knows") @Valid LocationDto location) {}

    public record CompleteRequest(@Schema(description = "The visit report; replaces the notes when given")
                                  @Size(max = NOTES_MAX) String report) {}

    public record PostponeRequest(
            @NotNull Instant scheduledStart,
            @NotNull Instant scheduledEnd,
            @Size(max = Postponement.REASON_MAX) String reason) {}

    public record CancelRequest(@Size(max = CANCEL_REASON_MAX) String reason) {}

    public record PostponementResponse(Instant fromStart, Instant fromEnd, Instant toStart, Instant toEnd,
            String reason, Instant postponedAt, String postponedBy) {

        static PostponementResponse of(Postponement p) {
            return new PostponementResponse(p.fromStart(), p.fromEnd(), p.toStart(), p.toEnd(), p.reason(),
                    p.postponedAt(), p.postponedBy());
        }
    }

    public record Tombstone(UUID id, Instant deletedAt) {}

    /**
     * One page of the change feed.
     *
     * @param items      visits created or changed, as they are now
     * @param deleted    visits deleted
     * @param nextCursor null on the last page; pass back as {@code ?cursor=} for the next one
     * @param nextSince  keep it after the last page and pass it as {@code ?since=} on the next sync
     */
    public record VisitChanges(List<VisitResponse> items, List<Tombstone> deleted, String nextCursor, Instant nextSince) {}

    private final VisitService visits;
    private final MergePatcher patcher;

    public VisitController(VisitService visits, MergePatcher patcher) {
        this.visits = visits;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List visits", description = "from/to bound the scheduled start (from inclusive, to exclusive), e.g. for a calendar.")
    public CursorPage<VisitResponse> list(
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID leadId,
            @RequestParam(required = false) UUID attendeeId,
            @RequestParam(required = false) VisitStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        VisitFilter filter = new VisitFilter(accountId, leadId, attendeeId, status, from, to, active);
        return CursorPage.of(visits.list(filter, page.after(), page.fetchSize()), page, Visit::getId, VisitResponse::of);
    }

    @GetMapping("/changes")
    @Operation(summary = "Sync: visits changed since a time",
            description = """
                    Visits created, changed or deleted since `since` (all of them when absent), oldest change \
                    first. Follow `nextCursor` until it is null, then keep `nextSince` for the next sync. \
                    A change can be delivered more than once: apply items by id and version.""")
    public VisitChanges changes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, null);
        ChangeCursor position = cursor == null || cursor.isBlank() ? null : ChangeCursor.decode(cursor);
        List<Change> rows = visits.changes(since, position == null ? null : position.changedAt(),
                position == null ? null : position.id(), page.fetchSize());
        boolean hasMore = rows.size() > page.limit();
        List<Change> changes = hasMore ? rows.subList(0, page.limit()) : rows;
        Change last = changes.isEmpty() ? null : changes.get(changes.size() - 1);
        return new VisitChanges(
                changes.stream().filter(c -> !c.deleted()).map(c -> VisitResponse.of(c.visit())).toList(),
                changes.stream().filter(Change::deleted).map(c -> new Tombstone(c.id(), c.changedAt())).toList(),
                hasMore && last != null ? new ChangeCursor(last.changedAt(), last.id()).encode() : null,
                last != null ? last.changedAt() : position != null ? position.changedAt() : since);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a visit")
    public ResponseEntity<VisitResponse> get(@PathVariable UUID id) {
        return Responses.ok(visits.get(id), VisitResponse::of);
    }

    @PostMapping
    @Operation(summary = "Schedule a visit", description = "To an account you can see. Send an Idempotency-Key, or a client-chosen id, so retries are safe.")
    public ResponseEntity<VisitResponse> schedule(@Valid @RequestBody ScheduleVisitRequest request) {
        return Responses.created(visits.schedule(request.id(), request.accountId(), request.scheduledStart(),
                request.scheduledEnd(), request.details()), VisitResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a visit", description = "JSON Merge Patch with If-Match. The schedule changes by postponing; the status by the commands.")
    public ResponseEntity<VisitResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Visit visit = visits.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(VisitDocument.of(current), patch, VisitDocument.class).details();
        });
        return Responses.ok(visit, VisitResponse::of);
    }

    @PostMapping("/{id}/check-in")
    @Operation(summary = "Check in", description = "Arrival at a scheduled visit. Requires If-Match.")
    public ResponseEntity<VisitResponse> checkIn(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody(required = false) CheckInRequest request) {
        GeoPoint location = request == null || request.location() == null ? null : request.location().toDomain();
        return Responses.ok(visits.checkIn(id, current -> ETags.requireMatch(ifMatch, current.version()), location),
                VisitResponse::of);
    }

    @PostMapping("/{id}/complete")
    @Operation(summary = "Complete", description = "With or without a check-in, so past visits can be logged. Final. Requires If-Match.")
    public ResponseEntity<VisitResponse> complete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody(required = false) CompleteRequest request) {
        return Responses.ok(visits.complete(id, current -> ETags.requireMatch(ifMatch, current.version()),
                request == null ? null : request.report()), VisitResponse::of);
    }

    @PostMapping("/{id}/postponements")
    @Operation(summary = "Postpone", description = "Moves a scheduled visit to a new time and records why. Requires If-Match.")
    public ResponseEntity<VisitResponse> postpone(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody PostponeRequest request) {
        return Responses.ok(visits.postpone(id, current -> ETags.requireMatch(ifMatch, current.version()),
                request.scheduledStart(), request.scheduledEnd(), request.reason()), VisitResponse::of);
    }

    @GetMapping("/{id}/postponements")
    @Operation(summary = "Postponement history", description = "Oldest first.")
    public List<PostponementResponse> postponements(@PathVariable UUID id) {
        return visits.postponements(id).stream().map(PostponementResponse::of).toList();
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel", description = "Final. Requires If-Match.")
    public ResponseEntity<VisitResponse> cancel(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody(required = false) CancelRequest request) {
        return Responses.ok(visits.cancel(id, current -> ETags.requireMatch(ifMatch, current.version()),
                request == null ? null : request.reason()), VisitResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a visit", description = "Not for completed visits (deactivate them). Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        visits.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
