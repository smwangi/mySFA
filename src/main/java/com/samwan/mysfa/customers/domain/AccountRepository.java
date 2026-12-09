package com.samwan.mysfa.customers.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface AccountRepository extends Repository<Account, UUID>, JpaSpecificationExecutor<Account> {

    Optional<Account> findById(UUID id);

    List<Account> findAllByIdIn(Collection<UUID> ids);

    Account save(Account account);

    void delete(Account account);
}
