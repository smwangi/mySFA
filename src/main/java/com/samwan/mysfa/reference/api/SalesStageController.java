package com.samwan.mysfa.reference.api;

import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_PATTERN;
import static com.samwan.mysfa.reference.domain.ReferenceItem.DESCRIPTION_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.NAME_MAX;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.SalesStage;
import com.samwan.mysfa.reference.domain.SalesStage.Outcome;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import com.samwan.mysfa.shared.domain.UuidV7;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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

/** The steps of the sales pipeline, with their order, default probability and outcome. */
@RestController
@RequestMapping("/api/v1/sales-stages")
@Tag(name = "Sales stages", description = "Pipeline stages. Sort by position for display.")
public class SalesStageController {

    public record SalesStageResponse(UUID id, String code, String name, String description, boolean active,
            int position, int probability, Outcome outcome, Instant createdAt, Instant updatedAt) {

        static SalesStageResponse of(SalesStage stage) {
            return new SalesStageResponse(stage.getId(), stage.code(), stage.name(), stage.description(),
                    stage.isActive(), stage.position(), stage.probability(), stage.outcome(),
                    stage.createdAt(), stage.updatedAt());
        }
    }

    public record CreateSalesStageRequest(
            @NotBlank @Size(max = CODE_MAX) @Pattern(regexp = CODE_PATTERN, message = "must be upper-case letters, digits and underscores, starting with a letter")
            String code,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            Boolean active,
            @Schema(description = "Display order, from 1") @NotNull @Min(1) Integer position,
            @Schema(description = "Default win probability in percent; 100 for WON, 0 for LOST") @NotNull @Min(0) @Max(100) Integer probability,
            @Schema(description = "Fixed once created") @NotNull Outcome outcome) {
    }

    /** The editable fields of a stage; the outcome is fixed. */
    public record SalesStageUpdate(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @NotNull Boolean active,
            @NotNull @Min(1) Integer position,
            @NotNull @Min(0) @Max(100) Integer probability) {

        static SalesStageUpdate of(SalesStage stage) {
            return new SalesStageUpdate(stage.name(), stage.description(), stage.isActive(), stage.position(), stage.probability());
        }

        void applyTo(SalesStage stage) {
            stage.rename(name);
            stage.describe(description);
            stage.setActive(active);
            stage.moveTo(position);
            stage.changeProbability(probability);
        }
    }

    private final ReferenceItemService<SalesStage> stages;
    private final MergePatcher patcher;

    public SalesStageController(ReferenceItemService<SalesStage> stages, MergePatcher patcher) {
        this.stages = stages;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List sales stages", description = "In creation order; sort by position for display.")
    public CursorPage<SalesStageResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(stages.list(active, page.after(), page.fetchSize()), page,
                SalesStage::getId, SalesStageResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a sales stage")
    public ResponseEntity<SalesStageResponse> get(@PathVariable UUID id) {
        return Responses.ok(stages.get(id), SalesStageResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a sales stage", description = "Requires ADMIN.")
    public ResponseEntity<SalesStageResponse> create(@Valid @RequestBody CreateSalesStageRequest request) {
        SalesStage stage = new SalesStage(UuidV7.next(), request.code(), request.name(), request.description(),
                request.active() == null || request.active(), request.position(), request.probability(), request.outcome());
        return Responses.created(stages.create(stage), SalesStageResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a sales stage", description = "Requires ADMIN and If-Match. JSON Merge Patch; the outcome cannot change.")
    public ResponseEntity<SalesStageResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        SalesStage stage = stages.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            patcher.apply(SalesStageUpdate.of(current), patch, SalesStageUpdate.class).applyTo(current);
        });
        return Responses.ok(stage, SalesStageResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a sales stage", description = "Requires ADMIN and If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        stages.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
