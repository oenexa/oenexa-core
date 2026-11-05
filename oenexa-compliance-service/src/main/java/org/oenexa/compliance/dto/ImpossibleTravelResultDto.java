package org.oenexa.compliance.dto;

import java.time.LocalDateTime;

public record ImpossibleTravelResultDto(
    String customerId,
    String fromCountry,
    String fromCity,
    Double fromLatitude,
    Double fromLongitude,
    String toCountry,
    String toCity,
    Double toLatitude,
    Double toLongitude,
    double distanceKm,
    double elapsedHours,
    double velocityKmh,
    boolean impossibleTravelDetected,
    boolean locationSpoofingDetected,
    String riskRating,
    String recommendation,
    LocalDateTime evaluatedAt
) {}
