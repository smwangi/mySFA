package com.samwan.mysfa.identity;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The identity module's published API (ADR 0010): who people are and who reports to whom, for
 * modules that assign records to staff and scope data by team.
 */
public interface StaffDirectory {

    /** The profile id of the person with this identity-provider subject, if they have signed in. */
    Optional<UUID> userIdOf(String subject);

    /** Everyone who reports to the manager, directly or indirectly (not the manager). */
    Set<UUID> reportsOf(UUID managerId);

    /** Whether the user exists and is active, i.e. may be given new work. */
    boolean isActiveUser(UUID userId);
}
