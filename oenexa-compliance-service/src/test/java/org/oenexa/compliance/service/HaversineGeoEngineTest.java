package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class HaversineGeoEngineTest {

    private HaversineGeoEngine geoEngine;

    @BeforeEach
    void setUp() {
        geoEngine = new HaversineGeoEngine();
    }

    @Test
    @DisplayName("Given identical coordinates, When calculateDistanceKm called, Then 0.0 is returned")
    void testCalculateDistanceKm_Identical() {
        double dist = geoEngine.calculateDistanceKm(40.7128, -74.0060, 40.7128, -74.0060);
        assertThat(dist).isEqualTo(0.0);

        // Same latitude but different longitude
        double distDiffLon = geoEngine.calculateDistanceKm(40.7128, -74.0060, 40.7128, -70.0000);
        assertThat(distDiffLon).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Given NYC and London coordinates, When calculateDistanceKm called, Then ~5570 km is returned")
    void testCalculateDistanceKm_NycToLondon() {
        // NYC (40.7128, -74.0060) to London (51.5074, -0.1278)
        double dist = geoEngine.calculateDistanceKm(40.7128, -74.0060, 51.5074, -0.1278);
        assertThat(dist).isBetween(5560.0, 5580.0);
    }

    @Test
    @DisplayName("Given null timestamps, When calculateVelocity called, Then velocity is 0.0 and impossible is false")
    void testCalculateVelocity_NullTimestamps() {
        HaversineGeoEngine.VelocityCalculation calc1 = geoEngine.calculateVelocity(
                40.7128, -74.0060, null,
                51.5074, -0.1278, LocalDateTime.now()
        );
        assertThat(calc1.velocityKmh()).isEqualTo(0.0);
        assertThat(calc1.isImpossibleTravel()).isFalse();

        HaversineGeoEngine.VelocityCalculation calc2 = geoEngine.calculateVelocity(
                40.7128, -74.0060, LocalDateTime.now(),
                51.5074, -0.1278, null
        );
        assertThat(calc2.velocityKmh()).isEqualTo(0.0);
        assertThat(calc2.isImpossibleTravel()).isFalse();
    }

    @Test
    @DisplayName("Given very small distance under 0.05 km, When calculateVelocity called, Then distance and velocity are 0.0")
    void testCalculateVelocity_NegligibleDistance() {
        LocalDateTime t1 = LocalDateTime.now().minusMinutes(5);
        LocalDateTime t2 = LocalDateTime.now();
        // Shift by less than 1 meter
        HaversineGeoEngine.VelocityCalculation calc = geoEngine.calculateVelocity(
                40.7128000, -74.0060000, t1,
                40.7128001, -74.0060001, t2
        );
        assertThat(calc.distanceKm()).isEqualTo(0.0);
        assertThat(calc.velocityKmh()).isEqualTo(0.0);
        assertThat(calc.isImpossibleTravel()).isFalse();
    }

    @Test
    @DisplayName("Given instant jump under 3.6s with non-trivial distance, When calculateVelocity called, Then speed is 99999.0 and impossible is true")
    void testCalculateVelocity_InstantJump() {
        LocalDateTime t1 = LocalDateTime.now();
        LocalDateTime t2 = t1.plusNanos(100_000); // fraction of a millisecond
        HaversineGeoEngine.VelocityCalculation calc = geoEngine.calculateVelocity(
                40.7128, -74.0060, t1,
                51.5074, -0.1278, t2
        );
        assertThat(calc.velocityKmh()).isEqualTo(99999.0);
        assertThat(calc.isImpossibleTravel()).isTrue();
    }

    @Test
    @DisplayName("Given realistic flight from NYC to London in 7 hours, When calculateVelocity called, Then speed is ~795 km/h and impossible is false")
    void testCalculateVelocity_NormalFlight() {
        LocalDateTime t1 = LocalDateTime.now().minusHours(7);
        LocalDateTime t2 = LocalDateTime.now();
        HaversineGeoEngine.VelocityCalculation calc = geoEngine.calculateVelocity(
                40.7128, -74.0060, t1,
                51.5074, -0.1278, t2
        );
        assertThat(calc.velocityKmh()).isBetween(790.0, 800.0);
        assertThat(calc.isImpossibleTravel()).isFalse();
    }

    @Test
    @DisplayName("Given impossible travel from NYC to London in 30 minutes, When calculateVelocity called, Then impossible is true")
    void testCalculateVelocity_ImpossibleTravel() {
        LocalDateTime t1 = LocalDateTime.now().minusMinutes(30);
        LocalDateTime t2 = LocalDateTime.now();
        HaversineGeoEngine.VelocityCalculation calc = geoEngine.calculateVelocity(
                40.7128, -74.0060, t1,
                51.5074, -0.1278, t2
        );
        assertThat(calc.velocityKmh()).isGreaterThan(800.0);
        assertThat(calc.isImpossibleTravel()).isTrue();
    }

    @Test
    @DisplayName("Given mock location or discrepant GPS/IP, When isLocationSpoofed called, Then true is returned")
    void testIsLocationSpoofed() {
        // Mock location flag is true
        assertThat(geoEngine.isLocationSpoofed(40.7128, -74.0060, 40.7128, -74.0060, true)).isTrue();

        // Null coordinates
        assertThat(geoEngine.isLocationSpoofed(null, -74.0060, 40.7128, -74.0060, false)).isFalse();
        assertThat(geoEngine.isLocationSpoofed(40.7128, null, 40.7128, -74.0060, false)).isFalse();
        assertThat(geoEngine.isLocationSpoofed(40.7128, -74.0060, null, -74.0060, false)).isFalse();
        assertThat(geoEngine.isLocationSpoofed(40.7128, -74.0060, 40.7128, null, false)).isFalse();

        // Matching GPS and IP (NYC) -> distance < 500 km -> false
        assertThat(geoEngine.isLocationSpoofed(40.7128, -74.0060, 40.7500, -73.9800, false)).isFalse();

        // Discrepant: IP in NYC, GPS in London (> 500 km) -> true
        assertThat(geoEngine.isLocationSpoofed(40.7128, -74.0060, 51.5074, -0.1278, false)).isTrue();
    }
}
