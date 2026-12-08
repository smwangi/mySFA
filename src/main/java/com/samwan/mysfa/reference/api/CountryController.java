package com.samwan.mysfa.reference.api;

import static com.samwan.mysfa.reference.domain.ReferenceItem.NAME_MAX;

import com.samwan.mysfa.reference.application.ReferenceItemService;
import com.samwan.mysfa.reference.domain.Country;
import com.samwan.mysfa.shared.api.CursorPage;
import com.samwan.mysfa.shared.api.ETags;
import com.samwan.mysfa.shared.api.JsonMergePatch;
import com.samwan.mysfa.shared.api.MergePatcher;
import com.samwan.mysfa.shared.api.PageQuery;
import com.samwan.mysfa.shared.api.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Countries are the fixed ISO 3166-1 list, seeded by migration: they can be renamed or retired
 * but not created or deleted.
 */
@RestController
@RequestMapping("/api/v1/countries")
@Tag(name = "Countries", description = "ISO 3166-1 countries. The code is the alpha-2 code.")
public class CountryController {

    /** @param code ISO 3166-1 alpha-2, e.g. {@code KE} */
    public record CountryResponse(UUID id, String code, String name, boolean active, Instant createdAt, Instant updatedAt) {

        static CountryResponse of(Country country) {
            return new CountryResponse(country.getId(), country.code(), country.name(), country.isActive(),
                    country.createdAt(), country.updatedAt());
        }
    }

    /** The editable fields of a country. */
    public record CountryUpdate(@NotBlank @Size(max = NAME_MAX) String name, @NotNull Boolean active) {

        static CountryUpdate of(Country country) {
            return new CountryUpdate(country.name(), country.isActive());
        }

        void applyTo(Country country) {
            country.rename(name);
            country.setActive(active);
        }
    }

    private final ReferenceItemService<Country> countries;
    private final MergePatcher patcher;

    public CountryController(ReferenceItemService<Country> countries, MergePatcher patcher) {
        this.countries = countries;
        this.patcher = patcher;
    }

    @GetMapping
    @Operation(summary = "List countries")
    public CursorPage<CountryResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        PageQuery page = PageQuery.of(limit, cursor);
        return CursorPage.of(countries.list(active, page.after(), page.fetchSize()), page, Country::getId, CountryResponse::of);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a country")
    public ResponseEntity<CountryResponse> get(@PathVariable UUID id) {
        return Responses.ok(countries.get(id), CountryResponse::of);
    }

    @PatchMapping(path = "/{id}", consumes = JsonMergePatch.MEDIA_TYPE)
    @Operation(summary = "Rename or retire a country", description = "Requires ADMIN and If-Match.")
    public ResponseEntity<CountryResponse> update(
            @PathVariable UUID id,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        Country country = countries.update(id, current -> {
            ETags.requireMatch(ifMatch, current.version());
            patcher.apply(CountryUpdate.of(current), patch, CountryUpdate.class).applyTo(current);
        });
        return Responses.ok(country, CountryResponse::of);
    }
}
