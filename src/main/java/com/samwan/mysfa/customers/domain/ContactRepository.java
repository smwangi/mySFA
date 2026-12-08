package com.samwan.mysfa.customers.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface ContactRepository extends Repository<Contact, UUID>, JpaSpecificationExecutor<Contact> {

    Optional<Contact> findById(UUID id);

    List<Contact> findAllByAccountId(UUID accountId);

    Contact save(Contact contact);

    void delete(Contact contact);
}
