package com.samwan.mysfa.reference.api;

import com.samwan.mysfa.reference.domain.ReferenceItem;
import java.time.Instant;
import java.util.UUID;

/** An item of a reference list. The version is not in the body: it is the response's {@code ETag}. */
public record ReferenceItemResponse(
        UUID id, String code, String name, String description, boolean active, Instant createdAt, Instant updatedAt) {

    static ReferenceItemResponse of(ReferenceItem item) {
        return new ReferenceItemResponse(item.getId(), item.code(), item.name(), item.description(),
                item.isActive(), item.createdAt(), item.updatedAt());
    }
}
