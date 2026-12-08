package com.samwan.mysfa.identity.api;

import static com.samwan.mysfa.identity.domain.NavigationModule.ICON_MAX;
import static com.samwan.mysfa.identity.domain.NavigationModule.ICON_PATTERN;
import static com.samwan.mysfa.identity.domain.NavigationModule.NAME_MAX;
import static com.samwan.mysfa.identity.domain.NavigationModule.PATH_MAX;
import static com.samwan.mysfa.identity.domain.NavigationModule.PATH_PATTERN;

import com.samwan.mysfa.identity.application.NavigationService;
import com.samwan.mysfa.identity.application.NavigationService.ModuleDetails;
import com.samwan.mysfa.identity.domain.Codes;
import com.samwan.mysfa.identity.domain.NavigationModule;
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
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;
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

/** Top-level navigation sections. Navigation controls what clients show, not what is allowed. */
@RestController
@RequestMapping("/api/v1/navigation/modules")
@Tag(name = "Navigation", description = "Server-driven navigation. Requires ADMIN or NAVIGATION_MANAGE.")
public class NavigationModuleController {

    public record ModuleResponse(UUID id, String code, String name, String icon, String path, int position,
            UUID countryId, Set<UUID> visibleToGroupIds, boolean active, Instant createdAt, Instant updatedAt) {

        static ModuleResponse of(NavigationModule m) {
            return new ModuleResponse(m.getId(), m.code(), m.name(), m.icon(), m.path(), m.position(), m.countryId(),
                    m.visibleToGroupIds(), m.isActive(), m.createdAt(), m.updatedAt());
        }
    }

    public record CreateModuleRequest(
            @NotBlank @Size(max = Codes.MAX) @Pattern(regexp = Codes.PATTERN, message = Validation.CODE_MESSAGE) String code,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Schema(description = "Icon name from the client's icon set", example = "map-pin")
            @Size(max = ICON_MAX) @Pattern(regexp = ICON_PATTERN) String icon,
            @Schema(description = "Client route", example = "/customers") @NotBlank @Size(max = PATH_MAX) @Pattern(regexp = PATH_PATTERN) String path,
            @NotNull @Min(1) Integer position,
            @Schema(description = "Show only in this country; null for all") UUID countryId,
            @Schema(description = "Show only to these groups; empty for everyone") Set<UUID> visibleToGroupIds,
            @Schema(description = "Defaults to true") Boolean active) {
    }

    public record ModuleDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = ICON_MAX) @Pattern(regexp = ICON_PATTERN) String icon,
            @NotBlank @Size(max = PATH_MAX) @Pattern(regexp = PATH_PATTERN) String path,
            @NotNull @Min(1) Integer position,
            UUID countryId,
            Set<UUID> visibleToGroupIds,
            @NotNull Boolean active) {

        static ModuleDocument of(NavigationModule m) {
            return new ModuleDocument(m.name(), m.icon(), m.path(), m.position(), m.countryId(), m.visibleToGroupIds(), m.isActive());
        }

        ModuleDetails details() {
            return new ModuleDetails(name, icon, path, position, countryId, groups(visibleToGroupIds), active);
        }
    }

    private final NavigationService navigation;
    private final MergePatcher patcher;

    public NavigationModuleController(NavigationService navigation, MergePatcher patcher) {
        this.navigation = navigation;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List navigation modules")
    public CursorPage<ModuleResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(navigation.listModules(active, page.after(), page.fetchSize()), page,
                NavigationModule::getId, ModuleResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a navigation module")
    public ResponseEntity<ModuleResponse> get(@PathVariable UUID id) {
        return Responses.ok(navigation.getModule(id), ModuleResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a navigation module")
    public ResponseEntity<ModuleResponse> create(@Valid @RequestBody CreateModuleRequest r) {
        NavigationModule module = navigation.createModule(r.code(), new ModuleDetails(r.name(), r.icon(), r.path(),
                r.position(), r.countryId(), groups(r.visibleToGroupIds()), r.active() == null || r.active()));
        return Responses.created(module, ModuleResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a navigation module", description = "JSON Merge Patch with If-Match.")
    public ResponseEntity<ModuleResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        NavigationModule module = navigation.updateModule(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(ModuleDocument.of(current), patch, ModuleDocument.class).details();
        });
        return Responses.ok(module, ModuleResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a navigation module", description = "Only once it has no menus. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        navigation.deleteModule(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }

    static Set<UUID> groups(Set<UUID> ids) {
        return ids == null ? Set.of() : Set.copyOf(ids);
    }
}
