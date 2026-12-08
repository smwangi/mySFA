package com.samwan.mysfa.customers.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface AccountRepository extends Repository<Account, UUID>, JpaSpecificationExecutor<Account> {

    Optional<Account> findById(UUID id);

    Account save(Account account);

    void delete(Account account);
}
