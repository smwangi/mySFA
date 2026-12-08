package com.samwan.mysfa.identity.domain;

import java.time.Instant;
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

    boolean existsByEmail(String email);

    boolean existsByEmployeeNumber(String employeeNumber);

    User save(User user);

    void delete(User user);

    /** Records activity without touching the version or audit columns, so it never causes a 412. */
    @Modifying
    @Query("update User u set u.lastSeenAt = :at where u.id = :id")
    void touch(@Param("id") UUID id, @Param("at") Instant at);
}
