package com.samwan.mysfa.assistant.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface StoredMessageRepository extends Repository<StoredMessage, UUID> {

    List<StoredMessage> findByConversationIdOrderByPosition(UUID conversationId);

    StoredMessage save(StoredMessage message);
}
