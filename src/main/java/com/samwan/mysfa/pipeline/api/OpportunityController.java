package com.samwan.mysfa.pipeline.api;

import static com.samwan.mysfa.pipeline.domain.Opportunity.DESCRIPTION_MAX;
import static com.samwan.mysfa.pipeline.domain.Opportunity.NAME_MAX;
import static com.samwan.mysfa.pipeline.domain.Opportunity.NEXT_STEP_MAX;

import com.samwan.mysfa.pipeline.application.OpportunityService;
import com.samwan.mysfa.pipeline.application.OpportunityService.OpportunityDetails;
import com.samwan.mysfa.pipeline.application.OpportunityService.OpportunityFilter;
import com.samwan.mysfa.pipeline.domain.Opportunity;
import com.samwan.mysfa.pipeline.domain.OpportunityStatus;
import com.samwan.mysfa.pipeline.domain.StageChange;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.MoneyDto;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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
 * Opportunities: potential deals moving through the sales stages. The stage changes only through
 * {@code POST /{id}/stage-transitions}, which keeps the history. Scoped like accounts (ADR 0011).
 */
@RestController
@RequestMapping("/api/v1/opportunities")
@Tag(name = "Opportunities", description = "Deals in the pipeline, scoped to the caller's own or team's.")
public class OpportunityController {

    public record OpportunityResponse(UUID id, String name, String description, String nextStep, UUID accountId,
            UUID contactId, UUID productId, UUID visitId, UUID leadSourceId, UUID opportunityTypeId, UUID industryId, UUID countryId,
            MoneyDto amount, int probability, UUID stageId, OpportunityStatus status, LocalDate expectedCloseDate,
            Instant closedAt, UUID ownerId, boolean active, Instant createdAt, String createdBy, Instant updatedAt) {

        static OpportunityResponse of(Opportunity o) {
            return new OpportunityResponse(o.getId(), o.name(), o.description(), o.nextStep(), o.accountId(), o.contactId(),
                    o.productId(), o.visitId(), o.leadSourceId(), o.opportunityTypeId(), o.industryId(), o.countryId(),
                    MoneyDto.of(o.amount()), o.probability(), o.stageId(), o.status(), o.expectedCloseDate(), o.closedAt(),
                    o.ownerId(), o.isActive(), o.createdAt(), o.createdBy(), o.updatedAt());
        }
    }

    public record CreateOpportunityRequest(
            @NotNull UUID accountId,
            @Schema(description = "An open sales stage") @NotNull UUID stageId,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @Size(max = NEXT_STEP_MAX) String nextStep,
            @Schema(description = "Must belong to the account") UUID contactId,
            UUID productId,
            @Schema(description = "The visit it came from; must be to the account") UUID visitId,
            UUID leadSourceId, UUID opportunityTypeId,
            @Schema(description = "Defaults to the account's") UUID industryId,
            @Schema(description = "Defaults to the account's") UUID countryId,
            @Valid MoneyDto amount,
            @Schema(description = "Defaults to the stage's") @Min(0) @Max(100) Integer probability,
            LocalDate expectedCloseDate,
            @Schema(description = "Defaults to the caller") UUID ownerId,
            @Schema(description = "Defaults to true") Boolean active) {

        OpportunityDetails details() {
            return new OpportunityDetails(name, description, nextStep, contactId, productId, visitId, leadSourceId, opportunityTypeId,
                    industryId, countryId, MoneyDto.toDomain(amount), probability, expectedCloseDate, ownerId,
                    active == null || active);
        }
    }

    /** The editable fields: the document a {@code PATCH} merges into. Stage and status change by transition. */
    public record OpportunityDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @Size(max = NEXT_STEP_MAX) String nextStep,
            UUID contactId, UUID productId, UUID visitId, UUID leadSourceId, UUID opportunityTypeId, UUID industryId,
            UUID countryId,
            @Valid MoneyDto amount,
            @NotNull @Min(0) @Max(100) Integer probability,
            LocalDate expectedCloseDate,
            UUID ownerId,
            @NotNull Boolean active) {

        static OpportunityDocument of(Opportunity o) {
            return new OpportunityDocument(o.name(), o.description(), o.nextStep(), o.contactId(), o.productId(),
                    o.visitId(), o.leadSourceId(), o.opportunityTypeId(), o.industryId(), o.countryId(), MoneyDto.of(o.amount()),
                    o.probability(), o.expectedCloseDate(), o.ownerId(), o.isActive());
        }

        OpportunityDetails details() {
            return new OpportunityDetails(name, description, nextStep, contactId, productId, visitId, leadSourceId, opportunityTypeId,
                    industryId, countryId, MoneyDto.toDomain(amount), probability, expectedCloseDate, ownerId, active);
        }
    }

    /**
     * @param probability for an open stage, overrides the stage's default; won is always 100, lost 0
     * @param note        why, e.g. the reason a deal was lost
     */
    public record StageTransitionRequest(
            @NotNull UUID stageId,
            @Min(0) @Max(100) Integer probability,
            @Size(max = StageChange.NOTE_MAX) String note) {
    }

    public record StageChangeResponse(UUID fromStageId, UUID toStageId, int probability, String note,
            Instant changedAt, String changedBy) {

        static StageChangeResponse of(StageChange c) {
            return new StageChangeResponse(c.fromStageId(), c.toStageId(), c.probability(), c.note(), c.changedAt(), c.changedBy());
        }
    }

    private final OpportunityService opportunities;
    private final MergePatcher patcher;

    public OpportunityController(OpportunityService opportunities, MergePatcher patcher) {
        this.opportunities = opportunities;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List opportunities")
    public CursorPage<OpportunityResponse> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) OpportunityStatus status,
            @RequestParam(required = false) UUID stageId,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID visitId,
            @Schema(description = "Expected close date on or after") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closingFrom,
            @Schema(description = "Expected close date on or before") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closingTo,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        OpportunityFilter filter = new OpportunityFilter(name, status, stageId, ownerId, accountId, productId, visitId, closingFrom, closingTo, active);
        return CursorPage.of(opportunities.list(filter, page.after(), page.fetchSize()), page, Opportunity::getId, OpportunityResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an opportunity")
    public ResponseEntity<OpportunityResponse> get(@PathVariable UUID id) {
        return Responses.ok(opportunities.get(id), OpportunityResponse::of);
    }

    @PostMapping
    @Operation(summary = "Open an opportunity", description = "On an account you can see, in an open stage.")
    public ResponseEntity<OpportunityResponse> create(@Valid @RequestBody CreateOpportunityRequest request) {
        return Responses.created(opportunities.create(request.accountId(), request.stageId(), request.details()),
                OpportunityResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change an opportunity", description = "JSON Merge Patch with If-Match. Use stage-transitions to change the stage.")
    public ResponseEntity<OpportunityResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Opportunity opportunity = opportunities.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(OpportunityDocument.of(current), patch, OpportunityDocument.class).details();
        });
        return Responses.ok(opportunity, OpportunityResponse::of);
    }

    @PostMapping("/{id}/stage-transitions")
    @Operation(summary = "Move to another stage", description = "Requires If-Match. Reaching a WON stage records the sale; WON is final, LOST can be reopened.")
    public ResponseEntity<OpportunityResponse> moveToStage(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody StageTransitionRequest request) {
        Opportunity opportunity = opportunities.moveToStage(id, current -> ETags.requireMatch(ifMatch, current.version()),
                request.stageId(), request.probability(), request.note());
        return Responses.ok(opportunity, OpportunityResponse::of);
    }

    @GetMapping("/{id}/stage-transitions")
    @Operation(summary = "Stage history", description = "Every stage the opportunity has been in, oldest first.")
    public List<StageChangeResponse> history(@PathVariable UUID id) {
        return opportunities.history(id).stream().map(StageChangeResponse::of).toList();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an opportunity", description = "Not for won deals (deactivate them). Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        opportunities.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
