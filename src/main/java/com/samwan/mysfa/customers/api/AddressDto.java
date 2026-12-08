package com.samwan.mysfa.customers.api;

import static com.samwan.mysfa.customers.domain.Address.CITY_MAX;
import static com.samwan.mysfa.customers.domain.Address.COUNTY_MAX;
import static com.samwan.mysfa.customers.domain.Address.LINE_MAX;
import static com.samwan.mysfa.customers.domain.Address.POSTAL_CODE_MAX;

import com.samwan.mysfa.customers.domain.Address;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** A postal or physical address; every part is optional. */
public record AddressDto(
        @Schema(example = "Kenyatta Avenue 12") @Size(max = LINE_MAX) String line1,
        @Size(max = LINE_MAX) String line2,
        @Schema(example = "Nairobi") @Size(max = CITY_MAX) String city,
        @Schema(description = "County, state or province", example = "Nairobi County") @Size(max = COUNTY_MAX) String county,
        @Schema(example = "00100") @Size(max = POSTAL_CODE_MAX) String postalCode) {

    static AddressDto of(Address address) {
        return address == null ? null
                : new AddressDto(address.line1(), address.line2(), address.city(), address.county(), address.postalCode());
    }

    static Address toDomain(AddressDto dto) {
        return dto == null ? null : new Address(dto.line1(), dto.line2(), dto.city(), dto.county(), dto.postalCode());
    }
}
