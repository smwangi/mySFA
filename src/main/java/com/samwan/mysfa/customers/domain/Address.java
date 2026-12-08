package com.samwan.mysfa.customers.domain;

import jakarta.persistence.Embeddable;

/**
 * A postal or physical address. {@code county} is the first-level subdivision (county, state,
 * province). All parts are optional; an address with no parts is stored as null.
 */
@Embeddable
public record Address(String line1, String line2, String city, String county, String postalCode) {

    public static final int LINE_MAX = 200;
    public static final int CITY_MAX = 100;
    public static final int COUNTY_MAX = 100;
    public static final int POSTAL_CODE_MAX = 20;

    public Address {
        line1 = Texts.optional(line1, "line1", LINE_MAX);
        line2 = Texts.optional(line2, "line2", LINE_MAX);
        city = Texts.optional(city, "city", CITY_MAX);
        county = Texts.optional(county, "county", COUNTY_MAX);
        postalCode = Texts.optional(postalCode, "postalCode", POSTAL_CODE_MAX);
    }

    /** Null when every part is empty, so "no address" has one representation. */
    public static Address ofNullable(Address address) {
        return address == null || address.isEmpty() ? null : address;
    }

    public boolean isEmpty() {
        return line1 == null && line2 == null && city == null && county == null && postalCode == null;
    }
}
