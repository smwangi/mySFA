package com.samwan.mysfa.identity.api;

import static com.samwan.mysfa.identity.domain.User.EMAIL_MAX;
import static com.samwan.mysfa.identity.domain.User.EMPLOYEE_NUMBER_MAX;
import static com.samwan.mysfa.identity.domain.User.JOB_TITLE_MAX;
import static com.samwan.mysfa.identity.domain.User.NAME_MAX;
import static com.samwan.mysfa.identity.domain.User.PHOTO_URL_MAX;

import com.samwan.mysfa.identity.application.UserService;
import com.samwan.mysfa.identity.application.UserService.UserChanges;
import com.samwan.mysfa.identity.application.UserService.UserDetails;
import com.samwan.mysfa.identity.domain.Gender;
import com.samwan.mysfa.identity.domain.User;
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
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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

/** The staff directory. Users are pre-registered here and linked to their sign-in account on first login. */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Staff directory. Requires ADMIN or the USERS_MANAGE permission.")
public class UserController {

    /** Body of {@code POST}: pre-registers a member of staff. */
    public record RegisterUserRequest(
            @Schema(description = "Must match the email the person signs in with") @NotBlank @Email @Size(max = EMAIL_MAX) String email,
            @NotBlank @Size(max = NAME_MAX) String firstName,
            @Size(max = NAME_MAX) String middleName,
            @Size(max = NAME_MAX) String lastName,
            @Size(max = 32) @Pattern(regexp = Validation.PHONE) String phone,
            @Size(max = PHOTO_URL_MAX) @Pattern(regexp = Validation.HTTPS_URL) String photoUrl,
            @Size(max = EMPLOYEE_NUMBER_MAX) String employeeNumber,
            @Size(max = JOB_TITLE_MAX) String jobTitle,
            Gender gender,
            UUID departmentId, UUID countryId, UUID regionId, UUID managerId,
            Set<UUID> groupIds,
            @Schema(description = "Defaults to true") Boolean activityAlerts,
            @Schema(description = "Defaults to true") Boolean active) {

        UserDetails details() {
            return new UserDetails(firstName, middleName, lastName, phone, photoUrl, employeeNumber, jobTitle, gender,
                    departmentId, countryId, regionId, managerId, groupIds,
                    activityAlerts == null || activityAlerts, active == null || active);
        }
    }

    /**
     * The editable fields of a user: the document a {@code PATCH} merges into. The email can
     * change only until the person first signs in.
     */
    public record UserDocument(
            @NotBlank @Email @Size(max = EMAIL_MAX) String email,
            @NotBlank @Size(max = NAME_MAX) String firstName,
            @Size(max = NAME_MAX) String middleName,
            @Size(max = NAME_MAX) String lastName,
            @Size(max = 32) @Pattern(regexp = Validation.PHONE) String phone,
            @Size(max = PHOTO_URL_MAX) @Pattern(regexp = Validation.HTTPS_URL) String photoUrl,
            @Size(max = EMPLOYEE_NUMBER_MAX) String employeeNumber,
            @Size(max = JOB_TITLE_MAX) String jobTitle,
            Gender gender,
            UUID departmentId, UUID countryId, UUID regionId, UUID managerId,
            Set<UUID> groupIds,
            @NotNull Boolean activityAlerts,
            @NotNull Boolean active) {

        static UserDocument of(User u) {
            return new UserDocument(u.email(), u.firstName(), u.middleName(), u.lastName(), u.phone(), u.photoUrl(),
                    u.employeeNumber(), u.jobTitle(), u.gender(), u.departmentId(), u.countryId(), u.regionId(),
                    u.managerId(), u.groupIds(), u.activityAlerts(), u.isActive());
        }

        UserChanges changes() {
            return new UserChanges(email, new UserDetails(firstName, middleName, lastName, phone, photoUrl, employeeNumber,
                    jobTitle, gender, departmentId, countryId, regionId, managerId, groupIds, activityAlerts, active));
        }
    }

    private final UserService users;
    private final MergePatcher patcher;

    public UserController(UserService users, MergePatcher patcher) {
        this.users = users;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List users")
    public CursorPage<UserResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(users.list(active, groupId, page.after(), page.fetchSize()), page, User::getId, UserResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a user")
    public ResponseEntity<UserResponse> get(@PathVariable UUID id) {
        return Responses.ok(users.get(id), UserResponse::of);
    }

    @PostMapping
    @Operation(summary = "Pre-register a user", description = "They are linked to their sign-in account the first time they log in with this email.")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterUserRequest request) {
        return Responses.created(users.register(request.email(), request.details()), UserResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Change a user", description = "JSON Merge Patch with If-Match. Set active to false to block the user.")
    public ResponseEntity<UserResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        User user = users.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            return patcher.apply(UserDocument.of(current), patch, UserDocument.class).changes();
        });
        return Responses.ok(user, UserResponse::of);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a registration", description = "Only for users who never signed in; deactivate the others. Requires If-Match.")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        users.delete(id, current -> ETags.requireMatch(ifMatch, current.version()));
        return ResponseEntity.noContent().build();
    }
}
