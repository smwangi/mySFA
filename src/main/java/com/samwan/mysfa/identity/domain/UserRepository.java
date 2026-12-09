package com.samwan.mysfa.identity.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends Repository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findById(UUID id);

    Optional<User> findBySubject(String subject);

    Optional<User> findByEmail(String email);

    List<User> findAllBySubjectIn(Collection<String> subjects);

    boolean existsByEmail(String email);

    boolean existsByEmployeeNumber(String employeeNumber);

    /** Everyone below the manager in the management chain; {@code union} stops at cycles. */
    @Query(value = """
            with recursive team(id) as (
                select id from users where manager_id = :managerId
                union
                select u.id from users u join team t on u.manager_id = t.id)
            select id from team
            """, nativeQuery = true)
    List<UUID> findReportsOf(@Param("managerId") UUID managerId);

    User save(User user);

    void delete(User user);

    /** Records activity without touching the version or audit columns, so it never causes a 412. */
    @Modifying
    @Query("update User u set u.lastSeenAt = :at where u.id = :id")
    void touch(@Param("id") UUID id, @Param("at") Instant at);
}
