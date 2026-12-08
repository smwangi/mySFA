package com.samwan.mysfa.pipeline.api;

import com.samwan.mysfa.pipeline.application.TargetService;
import com.samwan.mysfa.pipeline.domain.Target;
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
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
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

/** Yearly sales targets (quotas) and attainment. Setting them needs ADMIN or TARGETS_MANAGE. */
@RestController
@RequestMapping("/api/v1/targets")
@Tag(name = "Targets", description = "Yearly quotas for the company, a country and/or a person, with attainment.")
public class TargetController {

    public record TargetResponse(UUID id, int year,
            @Schema(description = "Null: all countries") UUID countryId,
            @Schema(description = "Null: everyone") UUID userId,
            MoneyDto amount, boolean active, Instant createdAt, Instant updatedAt) {

        static TargetResponse of(Target t) {
            return new TargetResponse(t.getId(), t.year(), t.countryId(), t.userId(), MoneyDto.of(t.amount()), t.isActive(),
                    t.createdAt(), t.updatedAt());
        }
    }

    public record CreateTargetRequest(
            @NotNull @Min(Target.MIN_YEAR) @Max(Target.MAX_YEAR) Integer year,
            UUID countryId, UUID userId,
            @NotNull @Valid MoneyDto amount) {
    }

    /** What can change; the year, country and person define the target and are fixed. */
    public record TargetDocument(@NotNull @Valid MoneyDto amount, @NotNull Boolean active) {

        static TargetDocument of(Target t) {
            return new TargetDocument(MoneyDto.of(t.amount()), t.isActive());
        }
    }

    /**
     * @param percent     achieved as a percentage of the target, one decimal
     * @param missedSales matching sales in another currency, not counted
     */
    public record AttainmentResponse(TargetResponse target, MoneyDto achieved, BigDecimal percent, long missedSales) {}

    private final TargetService targets;
    private final MergePatcher patcher;

    public TargetController(TargetService targets, MergePatcher patcher) {
        this.targets = targets;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List targets")
    public CursorPage<TargetResponse> list(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID countryId,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(targets.list(year, countryId, userId, active, page.after(), page.fetchSize()), page,
                Target::getId, TargetResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a target")
    public ResponseEntity<TargetResponse> get(@PathVariable UUID id) {
        return Responses.ok(targets.get(id), TargetResponse::of);
    }

    @GetMapping("/{id}/attainment")
    @Operation(summary = "How far sales have got", description = "Active sales in the target's year, country and person, in its currency.")
    public AttainmentResponse attainment(@PathVariable UUID id) {
        var a = targets.attainment(id);
        return new AttainmentResponse(TargetResponse.of(a.target()), MoneyDto.of(a.achieved()), a.percent(), a.missedSales());
    }

    @PostMapping
    @Operation(summary = "Set a target", description = "One per year, country and person.")
    public ResponseEntity<TargetResponse> create(@Valid @RequestBody CreateTargetRequest r) {
        return Responses.created(targets.create(r.year(), r.countryId(), r.userId(), MoneyDto.toDomain(r.amount())), TargetResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a target's amount or status", description = "JSON Merge Patch with If-Match.")
    public ResponseEntity<TargetResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Target target = targets.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            TargetDocument doc = patcher.apply(TargetDocument.of(current), patch, TargetDocument.class);
            current.setAmount(MoneyDto.toDomain(doc.amount()));
            current.setActive(doc.active());
        });
        return Responses.ok(target, TargetResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a target", description = "Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        targets.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
