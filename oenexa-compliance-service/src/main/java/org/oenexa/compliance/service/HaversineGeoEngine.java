package org.oenexa.compliance.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

@Component
public class HaversineGeoEngine {

    public static final double EARTH_RADIUS_KM = 6371.0;
    public static final double IMPOSSIBLE_TRAVEL_SPEED_THRESHOLD_KMH = 800.0;
    public static final double LOCATION_SPOOFING_DISTANCE_THRESHOLD_KM = 500.0;

    public record VelocityCalculation(
            double distanceKm,
            double elapsedHours,
            double velocityKmh,
            boolean isImpossibleTravel
    ) {}

    public double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        if (Double.compare(lat1, lat2) == 0 && Double.compare(lon1, lon2) == 0) {
            return 0.0;
        }

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(rLat1) * Math.cos(rLat2) * Math.sin(dLon / 2.0) * Math.sin(dLon / 2.0);

        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));

        return Math.round(EARTH_RADIUS_KM * c * 100.0) / 100.0;
    }

    public VelocityCalculation calculateVelocity(
            double lat1, double lon1, LocalDateTime time1,
            double lat2, double lon2, LocalDateTime time2
    ) {
        double distance = calculateDistanceKm(lat1, lon1, lat2, lon2);

        if (time1 == null || time2 == null) {
            return new VelocityCalculation(distance, 0.0, 0.0, false);
        }

        long millis = Math.abs(Duration.between(time1, time2).toMillis());
        double hours = millis / 3_600_000.0;

        if (distance <= 0.05) {
            return new VelocityCalculation(0.0, hours, 0.0, false);
        }

        if (hours < 0.001) {
            // Under ~3.6 seconds for non-trivial distance -> instant jump
            double speed = 99999.0;
            return new VelocityCalculation(distance, hours, speed, true);
        }

        double velocity = Math.round((distance / hours) * 100.0) / 100.0;
        boolean impossible = velocity > IMPOSSIBLE_TRAVEL_SPEED_THRESHOLD_KMH;

        return new VelocityCalculation(distance, hours, velocity, impossible);
    }

    public boolean isLocationSpoofed(
            Double ipLat, Double ipLon,
            Double gpsLat, Double gpsLon,
            boolean isMockLocation
    ) {
        if (isMockLocation) {
            return true;
        }

        if (ipLat == null || ipLon == null || gpsLat == null || gpsLon == null) {
            return false;
        }

        double distance = calculateDistanceKm(ipLat, ipLon, gpsLat, gpsLon);
        return distance > LOCATION_SPOOFING_DISTANCE_THRESHOLD_KM;
    }
}
