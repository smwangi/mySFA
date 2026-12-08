package com.samwan.mysfa.reference.api;

import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_PATTERN;
import static com.samwan.mysfa.reference.domain.ReferenceItem.DESCRIPTION_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.NAME_MAX;

import com.samwan.mysfa.reference.application.RegionService;
import com.samwan.mysfa.reference.domain.Region;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

/** Sales regions within a country. A region's country and code are fixed once created. */
@RestController
@RequestMapping("/api/v1/regions")
@Tag(name = "Regions", description = "Sales regions within a country.")
public class RegionController {

    public record RegionResponse(UUID id, UUID countryId, String code, String name, String description,
            boolean active, Instant createdAt, Instant updatedAt) {

        static RegionResponse of(Region region) {
            return new RegionResponse(region.getId(), region.countryId(), region.code(), region.name(),
                    region.description(), region.isActive(), region.createdAt(), region.updatedAt());
        }
    }

    /** @param code unique within the country */
    public record CreateRegionRequest(
            @NotNull UUID countryId,
            @NotBlank @Size(max = CODE_MAX) @Pattern(regexp = CODE_PATTERN, message = "must be upper-case letters, digits and underscores, starting with a letter")
            String code,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            Boolean active) {
    }

    private final RegionService regions;
    private final MergePatcher patcher;

    public RegionController(RegionService regions, MergePatcher patcher) {
        this.regions = regions;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List regions")
    public CursorPage<RegionResponse> list(
            @Parameter(description = "Only this country's regions") @RequestParam(required = false) UUID countryId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(regions.list(countryId, active, page.after(), page.fetchSize()), page,
                Region::getId, RegionResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a region")
    public ResponseEntity<RegionResponse> get(@PathVariable UUID id) {
        return Responses.ok(regions.get(id), RegionResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a region", description = "Requires ADMIN. The country must exist and be active.")
    public ResponseEntity<RegionResponse> create(@Valid @RequestBody CreateRegionRequest request) {
        Region region = regions.create(request.countryId(), request.code(), request.name(), request.description(),
                request.active() == null || request.active());
        return Responses.created(region, RegionResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a region", description = "Requires ADMIN and If-Match. JSON Merge Patch of name, description and active.")
    public ResponseEntity<RegionResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Region region = regions.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            patcher.apply(ReferenceItemUpdate.of(current), patch, ReferenceItemUpdate.class).applyTo(current);
        });
        return Responses.ok(region, RegionResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a region", description = "Requires ADMIN and If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        regions.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
