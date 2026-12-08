package com.samwan.mysfa.reference.api;

import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.CODE_PATTERN;
import static com.samwan.mysfa.reference.domain.ReferenceItem.DESCRIPTION_MAX;
import static com.samwan.mysfa.reference.domain.ReferenceItem.NAME_MAX;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of {@code POST} for the simple reference lists. */
public record CreateReferenceItemRequest(
        @Schema(description = "Stable key, unique in the list and never changed", example = "RETAIL")
        @NotBlank @Size(max = CODE_MAX) @Pattern(regexp = CODE_PATTERN, message = "must be upper-case letters, digits and underscores, starting with a letter")
        String code,
        @Schema(example = "Retail") @NotBlank @Size(max = NAME_MAX) String name,
        @Size(max = DESCRIPTION_MAX) String description,
        @Schema(description = "Defaults to true") Boolean active) {

    boolean isActive() {
        return active == null || active;
    }
}
