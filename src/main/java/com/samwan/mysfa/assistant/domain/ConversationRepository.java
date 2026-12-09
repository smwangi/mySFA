package com.samwan.mysfa.assistant.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

public interface ConversationRepository extends Repository<Conversation, UUID>, JpaSpecificationExecutor<Conversation> {

    Optional<Conversation> findById(UUID id);

    Conversation save(Conversation conversation);

    void delete(Conversation conversation);
}
