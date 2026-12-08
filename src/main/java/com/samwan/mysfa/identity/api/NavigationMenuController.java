package com.samwan.mysfa.identity.api;

import static com.samwan.mysfa.identity.domain.NavigationModule.NAME_MAX;
import static com.samwan.mysfa.identity.domain.NavigationModule.PATH_MAX;
import static com.samwan.mysfa.identity.domain.NavigationModule.PATH_PATTERN;

import com.samwan.mysfa.identity.application.NavigationService;
import com.samwan.mysfa.identity.application.NavigationService.MenuDetails;
import com.samwan.mysfa.identity.domain.Codes;
import com.samwan.mysfa.identity.domain.NavigationMenu;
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

/** Entries inside navigation modules. A menu belongs to one module for life; its code is unique there. */
@RestController
@RequestMapping("/api/v1/navigation/menus")
@Tag(name = "Navigation")
public class NavigationMenuController {

    public record MenuResponse(UUID id, UUID moduleId, String code, String name, String path, int position,
            Set<UUID> visibleToGroupIds, boolean active, Instant createdAt, Instant updatedAt) {

        static MenuResponse of(NavigationMenu m) {
            return new MenuResponse(m.getId(), m.moduleId(), m.code(), m.name(), m.path(), m.position(),
                    m.visibleToGroupIds(), m.isActive(), m.createdAt(), m.updatedAt());
        }
    }

    public record CreateMenuRequest(
            @NotNull UUID moduleId,
            @NotBlank @Size(max = Codes.MAX) @Pattern(regexp = Codes.PATTERN, message = Validation.CODE_MESSAGE) String code,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Schema(example = "/customers/accounts") @NotBlank @Size(max = PATH_MAX) @Pattern(regexp = PATH_PATTERN) String path,
            @NotNull @Min(1) Integer position,
            @Schema(description = "Narrow to these groups; empty for everyone who sees the module") Set<UUID> visibleToGroupIds,
            @Schema(description = "Defaults to true") Boolean active) {
    }

    public record MenuDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            @NotBlank @Size(max = PATH_MAX) @Pattern(regexp = PATH_PATTERN) String path,
            @NotNull @Min(1) Integer position,
            Set<UUID> visibleToGroupIds,
            @NotNull Boolean active) {

        static MenuDocument of(NavigationMenu m) {
            return new MenuDocument(m.name(), m.path(), m.position(), m.visibleToGroupIds(), m.isActive());
        }

        MenuDetails details() {
            return new MenuDetails(name, path, position, NavigationModuleController.groups(visibleToGroupIds), active);
        }
    }

    private final NavigationService navigation;
    private final MergePatcher patcher;

    public NavigationMenuController(NavigationService navigation, MergePatcher patcher) {
        this.navigation = navigation;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List navigation menus")
    public CursorPage<MenuResponse> list(
            @RequestParam(required = false) UUID moduleId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(navigation.listMenus(moduleId, active, page.after(), page.fetchSize()), page,
                NavigationMenu::getId, MenuResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a navigation menu")
    public ResponseEntity<MenuResponse> get(@PathVariable UUID id) {
        return Responses.ok(navigation.getMenu(id), MenuResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a navigation menu")
    public ResponseEntity<MenuResponse> create(@Valid @RequestBody CreateMenuRequest r) {
        NavigationMenu menu = navigation.createMenu(r.moduleId(), r.code(), new MenuDetails(r.name(), r.path(), r.position(),
                NavigationModuleController.groups(r.visibleToGroupIds()), r.active() == null || r.active()));
        return Responses.created(menu, MenuResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a navigation menu", description = "JSON Merge Patch with If-Match.")
    public ResponseEntity<MenuResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        NavigationMenu menu = navigation.updateMenu(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(MenuDocument.of(current), patch, MenuDocument.class).details();
        });
        return Responses.ok(menu, MenuResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a navigation menu", description = "Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        navigation.deleteMenu(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
