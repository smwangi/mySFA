package com.samwan.mysfa.identity.api;

import static com.samwan.mysfa.identity.domain.User.PHOTO_URL_MAX;

import com.samwan.mysfa.identity.application.NavigationService;
import com.samwan.mysfa.identity.application.UserGroupService;
import com.samwan.mysfa.identity.application.UserService;
import com.samwan.mysfa.identity.application.UserService.SelfChanges;
import com.samwan.mysfa.identity.application.UserService.SignIn;
import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** The signed-in user: their profile, what they may do, and their navigation. */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Me", description = "The signed-in user. Clients call GET /api/v1/me after login.")
public class MeController {

    public record GroupSummary(UUID id, String code, String name) {}

    /**
     * @param roles       from the identity provider, e.g. {@code SALES_REP}
     * @param permissions granted by the user's active groups (ADMIN may do everything regardless)
     */
    public record MeResponse(UserResponse profile, List<String> roles, Set<Permission> permissions, List<GroupSummary> groups) {}

    /** What users may change about themselves. */
    public record SelfDocument(
            @Size(max = 32) @Pattern(regexp = Validation.PHONE) String phone,
            @Size(max = PHOTO_URL_MAX) @Pattern(regexp = Validation.HTTPS_URL) String photoUrl,
            @NotNull Boolean activityAlerts) {

        static SelfDocument of(User u) {
            return new SelfDocument(u.phone(), u.photoUrl(), u.activityAlerts());
        }
    }

    public record MenuNode(String code, String name, String path) {}

    public record ModuleNode(String code, String name, String icon, String path, List<MenuNode> menus) {}

    private final UserService users;
    private final UserGroupService groups;
    private final NavigationService navigation;
    private final MergePatcher patcher;

    public MeController(UserService users, UserGroupService groups, NavigationService navigation, MergePatcher patcher) {
        this.users = users;
        this.groups = groups;
        this.navigation = navigation;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "Get my profile", description = "Links or creates the profile on first sign-in.")
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Jwt jwt) {
        User user = profileOf(jwt);
        return ResponseEntity.ok().eTag(ETags.of(user.version())).body(describe(user));
    }

    @PatchMapping(consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change my phone, photo or alert settings", description = "JSON Merge Patch with If-Match.")
    public ResponseEntity<MeResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        User user = users.updateSelf(profileOf(jwt).getId(), current -> {
            ETags.requireMatch(ifMatch, current.version());
            SelfDocument doc = patcher.apply(SelfDocument.of(current), patch, SelfDocument.class);
            return new SelfChanges(doc.phone(), doc.photoUrl(), doc.activityAlerts());
        });
        return ResponseEntity.ok().eTag(ETags.of(user.version())).body(describe(user));
    }

    @GetMapping("/navigation")
    @Operation(summary = "Get my navigation", description = "Modules and menus for my groups and country, in display order.")
    public List<ModuleNode> navigation(@AuthenticationPrincipal Jwt jwt) {
        return navigation.navigationFor(profileOf(jwt), CurrentCaller.isAdmin()).stream()
                .map(view -> new ModuleNode(view.module().code(), view.module().name(), view.module().icon(),
                        view.module().path(),
                        view.menus().stream().map(m -> new MenuNode(m.code(), m.name(), m.path())).toList()))
                .toList();
    }

    private User profileOf(Jwt jwt) {
        return users.signIn(SignIn.from(jwt)).orElseThrow(() -> new BusinessRuleViolation("no-profile",
                "Your account has no verified email, so it cannot be linked to a mySFA profile."));
    }

    private MeResponse describe(User user) {
        List<String> roles = CurrentCaller.authorities().stream()
                .filter(a -> a.startsWith("ROLE_")).map(a -> a.substring(5)).sorted().toList();
        List<GroupSummary> memberOf = groups.findAll(user.groupIds()).stream()
                .map(g -> new GroupSummary(g.getId(), g.code(), g.name())).toList();
        return new MeResponse(UserResponse.of(user), roles, groups.effectivePermissions(user.groupIds()), memberOf);
    }
}
