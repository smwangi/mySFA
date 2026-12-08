package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.domain.Gender;
import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.identity.domain.UserGroup;
import com.samwan.mysfa.identity.domain.UserRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.Permission;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The staff directory (ADR 0010): registering, editing and signing users in. */
@Service
@Transactional
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final int MAX_MANAGEMENT_DEPTH = 100;

    /** Everything about a user that an administrator edits, apart from the email. */
    public record UserDetails(
            String firstName, String middleName, String lastName, String phone, String photoUrl,
            String employeeNumber, String jobTitle, Gender gender,
            UUID departmentId, UUID countryId, UUID regionId, UUID managerId,
            Set<UUID> groupIds, boolean activityAlerts, boolean active) {

        public UserDetails {
            groupIds = groupIds == null ? Set.of() : Set.copyOf(groupIds);
        }
    }

    /** A user's new state: the email and the details. */
    public record UserChanges(String email, UserDetails details) {}

    /** What the user may change about themselves. */
    public record SelfChanges(String phone, String photoUrl, boolean activityAlerts) {}

    /** The identity provider's claims about whoever is signing in. */
    public record SignIn(String subject, String email, boolean emailVerified, String givenName, String familyName) {

        /** The standard OpenID Connect claims of an access token. */
        public static SignIn from(Jwt jwt) {
            return new SignIn(jwt.getSubject(), jwt.getClaimAsString("email"),
                    Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")),
                    jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name"));
        }
    }

    private final UserRepository users;
    private final UserGroupService groups;
    private final ReferenceLookup references;
    private final AccessCache accessCache;
    private final Clock clock;

    UserService(UserRepository users, UserGroupService groups, ReferenceLookup references, AccessCache accessCache, Clock clock) {
        this.users = users;
        this.groups = groups;
        this.references = references;
        this.accessCache = accessCache;
        this.clock = clock;
    }

    /**
     * @param active  only active (true) or deactivated (false) users; null for both
     * @param groupId only members of this group; null for all
     */
    @Transactional(readOnly = true)
    public List<User> list(Boolean active, UUID groupId, UUID after, int limit) {
        Specification<User> inGroup = groupId == null ? null : (root, query, cb) -> cb.equal(root.join("groupIds"), groupId);
        return Pages.after(users, Pages.allOf(Pages.equal("active", active), inGroup), after, limit);
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    /** Pre-registers a member of staff; they are linked to their sign-in account on first login. */
    public User register(String email, UserDetails details) {
        String normalized = User.normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            throw new AlreadyExistsException("A user with email " + normalized + " already exists.");
        }
        User user = new User(UuidV7.next(), normalized, details.firstName(), details.middleName(), details.lastName());
        apply(user, details, true);
        return users.save(user);
    }

    /** {@code edit} checks the caller's precondition and returns the user's new state. */
    public User update(UUID id, Function<User, UserChanges> edit) {
        User user = get(id);
        UserChanges changes = edit.apply(user);
        if (!User.normalizeEmail(changes.email()).equals(user.email())) {
            if (users.existsByEmail(User.normalizeEmail(changes.email()))) {
                throw new AlreadyExistsException("A user with email " + changes.email() + " already exists.");
            }
            user.changeEmail(changes.email());
        }
        apply(user, changes.details(), false);
        accessCache.evictAllAfterCommit();
        return user;
    }

    /** The signed-in user's own edits. */
    public User updateSelf(UUID id, Function<User, SelfChanges> edit) {
        User user = get(id);
        SelfChanges changes = edit.apply(user);
        user.updateContact(changes.phone(), changes.photoUrl());
        user.setActivityAlerts(changes.activityAlerts());
        return user;
    }

    /**
     * Deletes a registration made by mistake. Someone who has signed in is deactivated instead,
     * which keeps their history attributable.
     */
    public void delete(UUID id, Consumer<User> precondition) {
        User user = get(id);
        precondition.accept(user);
        if (user.isLinked()) {
            throw new BusinessRuleViolation("user-has-signed-in",
                    "This user has signed in, so they cannot be deleted. Deactivate them instead.");
        }
        UserGroupService.requireMayGrant(Set.of(), groups.effectivePermissions(user.groupIds()));
        users.delete(user);
    }

    /**
     * Finds the profile of whoever is signing in, linking or creating it on first sign-in:
     * <ol>
     *   <li>a profile already linked to the token's subject;</li>
     *   <li>otherwise a pre-registered, unlinked profile with the token's email, which is then
     *       linked; only a <em>verified</em> email can claim a profile;</li>
     *   <li>otherwise a new minimal profile, with no groups.</li>
     * </ol>
     * Callers without a verified email (e.g. machine clients) get no profile.
     */
    public Optional<User> signIn(SignIn signIn) {
        Optional<User> linked = users.findBySubject(signIn.subject());
        if (linked.isPresent()) {
            User user = linked.get();
            if (signIn.emailVerified() && signIn.email() != null) {
                String email = User.normalizeEmail(signIn.email());
                if (!email.equals(user.email()) && !users.existsByEmail(email)) {
                    user.syncEmailFromIdentityProvider(email);
                }
            }
            users.touch(user.getId(), clock.instant());
            return linked;
        }
        if (signIn.email() == null || !signIn.emailVerified()) {
            return Optional.empty();
        }
        String email = User.normalizeEmail(signIn.email());
        User user = users.findByEmail(email).orElse(null);
        if (user != null && user.isLinked()) {
            log.warn("Email {} belongs to a profile linked to another account; not linking subject {}", email, signIn.subject());
            return Optional.empty();
        }
        if (user == null) {
            user = users.save(new User(UuidV7.next(), email, firstNameOf(signIn, email), null, blankToNull(signIn.familyName())));
            log.info("Created a profile for {} on first sign-in", email);
        }
        user.linkTo(signIn.subject());
        users.touch(user.getId(), clock.instant());
        return Optional.of(user);
    }

    private void apply(User user, UserDetails details, boolean isNew) {
        references.requireUsable(ReferenceList.DEPARTMENTS, details.departmentId(), isNew ? null : user.departmentId(), "department");
        references.requireUsable(ReferenceList.COUNTRIES, details.countryId(), isNew ? null : user.countryId(), "country");
        references.requireUsable(ReferenceList.REGIONS, details.regionId(), isNew ? null : user.regionId(), "region");
        if (!Objects.equals(details.regionId(), user.regionId()) || !Objects.equals(details.countryId(), user.countryId())) {
            references.requireRegionInCountry(details.regionId(), details.countryId());
        }
        if (details.employeeNumber() != null && !details.employeeNumber().isBlank()
                && !details.employeeNumber().strip().equals(user.employeeNumber())
                && users.existsByEmployeeNumber(details.employeeNumber().strip())) {
            throw new AlreadyExistsException("Employee number " + details.employeeNumber() + " is already in use.");
        }
        if (!Objects.equals(details.managerId(), user.managerId())) {
            requireValidManager(user, details.managerId());
        }
        Set<UUID> currentGroups = isNew ? Set.of() : user.groupIds();
        if (!details.groupIds().equals(currentGroups) || !Objects.equals(details.countryId(), user.countryId())) {
            List<UserGroup> newGroups = groups.existing(details.groupIds());
            for (UserGroup group : newGroups) {
                if (!group.admits(details.countryId())) {
                    throw new BusinessRuleViolation("group-country-mismatch",
                            "Group " + group.code() + " is limited to another country.");
                }
            }
            Set<Permission> before = groups.effectivePermissions(currentGroups);
            Set<Permission> after = groups.effectivePermissions(details.groupIds());
            UserGroupService.requireMayGrant(after, before);
        }

        user.rename(details.firstName(), details.middleName(), details.lastName());
        user.updateContact(details.phone(), details.photoUrl());
        user.updateEmployment(details.employeeNumber(), details.jobTitle(), details.departmentId());
        user.assignTerritory(details.countryId(), details.regionId());
        user.reportTo(details.managerId());
        user.setGender(details.gender());
        user.assignGroups(details.groupIds());
        user.setActivityAlerts(details.activityAlerts());
        if (details.active()) {
            user.activate();
        } else {
            user.deactivate();
        }
    }

    /** The manager must exist, and the chain of managers above them must not lead back to the user. */
    private void requireValidManager(User user, UUID managerId) {
        Set<UUID> seen = new HashSet<>();
        UUID current = managerId;
        while (current != null) {
            if (current.equals(user.getId())) {
                throw new BusinessRuleViolation("manager-cycle", "This would make the user manage themselves.");
            }
            if (!seen.add(current) || seen.size() > MAX_MANAGEMENT_DEPTH) {
                break; // an existing cycle elsewhere; not this change's concern
            }
            Optional<User> manager = users.findById(current);
            if (manager.isEmpty()) {
                if (current.equals(managerId)) {
                    throw new BusinessRuleViolation("unknown-manager", "There is no user " + managerId + ".");
                }
                break; // a deleted manager higher up ends the chain
            }
            current = manager.get().managerId();
        }
    }

    private static String firstNameOf(SignIn signIn, String email) {
        String given = blankToNull(signIn.givenName());
        return given != null ? given : email.substring(0, email.indexOf('@'));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
