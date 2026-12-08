package com.samwan.mysfa.reference.api;

import static com.samwan.mysfa.reference.domain.ReferenceItem.DESCRIPTION_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.NAME_MAX;

import com.samwan.mysfa.reference.domain.ReferenceItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The editable fields of a simple reference item: the document a {@code PATCH} merges into.
 * The code is not here, so patching it is rejected.
 */
public record ReferenceItemUpdate(
        @NotBlank @Size(max = NAME_MAX) String name,
        @Size(max = DESCRIPTION_MAX) String description,
        @NotNull Boolean active) {

    static ReferenceItemUpdate of(ReferenceItem item) {
        return new ReferenceItemUpdate(item.name(), item.description(), item.isActive());
    }

    void applyTo(ReferenceItem item) {
        item.rename(name);
        item.describe(description);
        item.setActive(active);
    }
}
