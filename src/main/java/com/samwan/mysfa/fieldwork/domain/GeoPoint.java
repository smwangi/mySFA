package com.samwan.mysfa.fieldwork.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** A WGS 84 position in decimal degrees, stored to six places (about 10 cm). */
@Embeddable
public record GeoPoint(
        @Column(name = "check_in_latitude", precision = 9, scale = 6) BigDecimal latitude,
        @Column(name = "check_in_longitude", precision = 9, scale = 6) BigDecimal longitude) {

    public static final int SCALE = 6;
    private static final BigDecimal MAX_LATITUDE = BigDecimal.valueOf(90);
    private static final BigDecimal MAX_LONGITUDE = BigDecimal.valueOf(180);

    public GeoPoint {
        Objects.requireNonNull(latitude, "latitude");
        Objects.requireNonNull(longitude, "longitude");
        if (latitude.abs().compareTo(MAX_LATITUDE) > 0 || longitude.abs().compareTo(MAX_LONGITUDE) > 0) {
            throw new IllegalArgumentException("Latitude must be within ±90 and longitude within ±180");
        }
        latitude = latitude.setScale(SCALE, RoundingMode.HALF_UP);
        longitude = longitude.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
