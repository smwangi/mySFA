package com.samwan.mysfa.identity.application;

import com.samwan.mysfa.identity.domain.User;
import com.samwan.mysfa.identity.domain.UserGroup;
import com.samwan.mysfa.identity.domain.UserGroupRepository;
import com.samwan.mysfa.identity.domain.UserRepository;
import com.samwan.mysfa.reference.ReferenceList;
import com.samwan.mysfa.reference.ReferenceLookup;
import com.samwan.mysfa.shared.persistence.Pages;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.BusinessRuleViolation;
import com.samwan.mysfa.shared.domain.NotFoundException;
import com.samwan.mysfa.shared.domain.UuidV7;
import com.samwan.mysfa.shared.security.CurrentCaller;
import com.samwan.mysfa.shared.security.Permission;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** User groups and the permissions they grant (ADR 0010). */
@Service
@Transactional
public class UserGroupService {

    /** The editable state of a group. */
    public record GroupDetails(String name, String description, UUID countryId, Set<Permission> permissions, boolean active) {}

    private final UserGroupRepository groups;
    private final UserRepository users;
    private final ReferenceLookup references;
    private final AccessCache accessCache;

    UserGroupService(UserGroupRepository groups, UserRepository users, ReferenceLookup references, AccessCache accessCache) {
        this.groups = groups;
        this.users = users;
        this.references = references;
        this.accessCache = accessCache;
    }

    @Transactional(readOnly = true)
    public List<UserGroup> list(Boolean active, UUID after, int limit) {
        return Pages.after(groups, Pages.equal("active", active), after, limit);
    }

    @Transactional(readOnly = true)
    public UserGroup get(UUID id) {
        return groups.findById(id).orElseThrow(() -> new NotFoundException("User group", id));
    }

    public UserGroup create(String code, GroupDetails details) {
        if (groups.existsByCode(code)) {
            throw new AlreadyExistsException("User group with code " + code + " already exists.");
        }
        references.requireUsable(ReferenceList.COUNTRIES, details.countryId(), null, "country");
        requireMayGrant(details.permissions(), Set.of());
        UserGroup group = new UserGroup(UuidV7.next(), code, details.name(), details.description(),
                details.countryId(), details.permissions());
        group.setActive(details.active());
        return groups.save(group);
    }

    /** {@code edit} checks the caller's precondition and returns the group's new state. */
    public UserGroup update(UUID id, Function<UserGroup, GroupDetails> edit) {
        UserGroup group = get(id);
        GroupDetails details = edit.apply(group);
        references.requireUsable(ReferenceList.COUNTRIES, details.countryId(), group.countryId(), "country");
        if (details.countryId() != null && !details.countryId().equals(group.countryId())
                && users.exists(memberOutside(id, details.countryId()))) {
            throw new BusinessRuleViolation("group-has-members-elsewhere",
                    "Some members work in another country; move or remove them first.");
        }
        requireMayGrant(details.permissions(), group.permissions());
        group.rename(details.name(), details.description());
        group.limitToCountry(details.countryId());
        group.grant(details.permissions());
        group.setActive(details.active());
        accessCache.evictAllAfterCommit();
        return group;
    }

    /** Deleting a group removes what it granted from every member. */
    public void delete(UUID id, Consumer<UserGroup> precondition) {
        UserGroup group = get(id);
        precondition.accept(group);
        requireMayGrant(Set.of(), group.permissions());
        groups.delete(group);
        accessCache.evictAllAfterCommit();
    }

    /** The groups among {@code ids} that exist, or a {@code unknown-group} violation. */
    @Transactional(readOnly = true)
    public List<UserGroup> existing(Collection<UUID> ids) {
        List<UserGroup> found = ids.isEmpty() ? List.of() : groups.findAllByIdIn(ids);
        if (found.size() != Set.copyOf(ids).size()) {
            throw new BusinessRuleViolation("unknown-group", "One or more groups do not exist.");
        }
        return found;
    }

    /** The groups among {@code ids} that still exist, active or not. */
    @Transactional(readOnly = true)
    public List<UserGroup> findAll(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of() : groups.findAllByIdIn(ids);
    }

    /** Ids of the active, existing groups among {@code ids}. */
    @Transactional(readOnly = true)
    public Set<UUID> activeGroupIds(Collection<UUID> ids) {
        return ids.isEmpty() ? Set.of() : groups.findAllByIdIn(ids).stream()
                .filter(UserGroup::isActive).map(UserGroup::getId).collect(Collectors.toUnmodifiableSet());
    }

    /** What membership of these groups grants. */
    @Transactional(readOnly = true)
    public Set<Permission> effectivePermissions(Collection<UUID> ids) {
        Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        if (!ids.isEmpty()) {
            groups.findAllByIdIn(ids).forEach(group -> permissions.addAll(group.effectivePermissions()));
        }
        return permissions;
    }

    /**
     * Guards against privilege escalation: a caller who is not ADMIN may only add or remove
     * permissions they hold themselves, through groups or by assigning members.
     */
    static void requireMayGrant(Set<Permission> after, Set<Permission> before) {
        if (CurrentCaller.isAdmin()) {
            return;
        }
        Set<Permission> changed = EnumSet.noneOf(Permission.class);
        after.stream().filter(p -> !before.contains(p)).forEach(changed::add);
        before.stream().filter(p -> !after.contains(p)).forEach(changed::add);
        for (Permission permission : changed) {
            if (!CurrentCaller.holds(permission)) {
                throw new AccessDeniedException("Only holders of " + permission + " may grant or revoke it.");
            }
        }
    }

    private static Specification<User> memberOutside(UUID groupId, UUID countryId) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.join("groupIds"), groupId),
                cb.or(cb.isNull(root.get("countryId")), cb.notEqual(root.get("countryId"), countryId)));
    }
}
