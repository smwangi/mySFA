package com.samwan.mysfa.identity.api;

import com.samwan.mysfa.identity.domain.Gender;
import com.samwan.mysfa.identity.domain.User;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * A user in the staff directory.
 *
 * @param signedIn whether the person has signed in, which links the profile to their account
 */
public record UserResponse(
        UUID id, String email, String firstName, String middleName, String lastName, String displayName,
        String phone, String photoUrl, String employeeNumber, String jobTitle, Gender gender,
        UUID departmentId, UUID countryId, UUID regionId, UUID managerId, Set<UUID> groupIds,
        boolean activityAlerts, boolean active, boolean signedIn, Instant lastSeenAt,
        Instant createdAt, Instant updatedAt) {

    static UserResponse of(User u) {
        return new UserResponse(u.getId(), u.email(), u.firstName(), u.middleName(), u.lastName(), u.displayName(),
                u.phone(), u.photoUrl(), u.employeeNumber(), u.jobTitle(), u.gender(),
                u.departmentId(), u.countryId(), u.regionId(), u.managerId(), u.groupIds(),
                u.activityAlerts(), u.isActive(), u.isLinked(), u.lastSeenAt(), u.createdAt(), u.updatedAt());
    }
}
