package com.samwan.mysfa.identity.api;

import static com.samwan.mysfa.identity.domain.UserGroup.DESCRIPTION_MAX;
import static com.samwan.mysfa.identity.domain.UserGroup.NAME_MAX;

import com.samwan.mysfa.identity.application.UserGroupService;
import com.samwan.mysfa.identity.application.UserGroupService.GroupDetails;
import com.samwan.mysfa.identity.domain.Codes;
import com.samwan.mysfa.identity.domain.UserGroup;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import com.samwan.mysfa.shared.security.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.EnumSet;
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

/**
 * User groups: what their members may do (permissions) and see (navigation). Callers who are not
 * ADMIN may only grant or revoke permissions they hold themselves.
 */
@RestController
@RequestMapping("/api/v1/user-groups")
@Tag(name = "User groups", description = "Groups grant permissions and navigation. Requires ADMIN or USERS_MANAGE.")
public class UserGroupController {

    public record GroupResponse(UUID id, String code, String name, String description, UUID countryId,
            Set<Permission> permissions, boolean active, Instant createdAt, Instant updatedAt) {

        static GroupResponse of(UserGroup g) {
            return new GroupResponse(g.getId(), g.code(), g.name(), g.description(), g.countryId(),
                    g.permissions(), g.isActive(), g.createdAt(), g.updatedAt());
        }
    }

    public record CreateGroupRequest(
            @NotBlank @Size(max = Codes.MAX) @Pattern(regexp = Codes.PATTERN, message = Validation.CODE_MESSAGE) String code,
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @Schema(description = "Limit the group to one country; null for all") UUID countryId,
            Set<Permission> permissions,
            @Schema(description = "Defaults to true") Boolean active) {
    }

    /** The editable fields of a group; the code is fixed. */
    public record GroupDocument(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            UUID countryId,
            Set<Permission> permissions,
            @NotNull Boolean active) {

        static GroupDocument of(UserGroup g) {
            return new GroupDocument(g.name(), g.description(), g.countryId(), g.permissions(), g.isActive());
        }

        GroupDetails details() {
            return new GroupDetails(name, description, countryId, permissionSet(permissions), active);
        }
    }

    private final UserGroupService groups;
    private final MergePatcher patcher;

    public UserGroupController(UserGroupService groups, MergePatcher patcher) {
        this.groups = groups;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List user groups")
    public CursorPage<GroupResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(groups.list(active, page.after(), page.fetchSize()), page, UserGroup::getId, GroupResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user group")
    public ResponseEntity<GroupResponse> get(@PathVariable UUID id) {
        return Responses.ok(groups.get(id), GroupResponse::of);
    }

    @PostMapping
    @Operation(summary = "Create a user group")
    public ResponseEntity<GroupResponse> create(@Valid @RequestBody CreateGroupRequest request) {
        UserGroup group = groups.create(request.code(), new GroupDetails(request.name(), request.description(),
                request.countryId(), permissionSet(request.permissions()), request.active() == null || request.active()));
        return Responses.created(group, GroupResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a user group", description = "JSON Merge Patch with If-Match. permissions is replaced as a whole.")
    public ResponseEntity<GroupResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        UserGroup group = groups.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(GroupDocument.of(current), patch, GroupDocument.class).details();
        });
        return Responses.ok(group, GroupResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user group", description = "Its members lose what it granted. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        groups.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }

    private static Set<Permission> permissionSet(Set<Permission> permissions) {
        return permissions == null || permissions.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(permissions);
    }
}
