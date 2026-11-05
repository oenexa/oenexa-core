package org.oenexa.compliance.service.impl;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.kafka.DeviceEventPublisher;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.service.DeviceIntelligenceService;
import org.oenexa.compliance.service.DeviceRiskEngine;
import org.oenexa.compliance.service.HaversineGeoEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class DeviceIntelligenceServiceImpl implements DeviceIntelligenceService {

    private final DeviceIntelligenceRepository deviceIntelligenceRepository;
    private final HaversineGeoEngine haversineGeoEngine;
    private final DeviceRiskEngine deviceRiskEngine;
    private final DeviceEventPublisher deviceEventPublisher;

    public DeviceIntelligenceServiceImpl(
            DeviceIntelligenceRepository deviceIntelligenceRepository,
            HaversineGeoEngine haversineGeoEngine,
            DeviceRiskEngine deviceRiskEngine,
            DeviceEventPublisher deviceEventPublisher
    ) {
        this.deviceIntelligenceRepository = deviceIntelligenceRepository;
        this.haversineGeoEngine = haversineGeoEngine;
        this.deviceRiskEngine = deviceRiskEngine;
        this.deviceEventPublisher = deviceEventPublisher;
    }

    @Override
    @Transactional
    public DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request) {
        int customerCount = resolveAssociatedCustomerCount(request.deviceFingerprint(), request.customerId());
        boolean locationSpoofed = haversineGeoEngine.isLocationSpoofed(
                request.ipLatitude(), request.ipLongitude(),
                request.gpsLatitude(), request.gpsLongitude(),
                request.isMockLocation()
        );

        HaversineGeoEngine.VelocityCalculation calc = calculateTravelVelocity(
                request.customerId(), request.ipLatitude(), request.ipLongitude(), LocalDateTime.now()
        );

        DeviceRiskEngine.DeviceRiskAssessment assessment = deviceRiskEngine.evaluate(
                request, calc.isImpossibleTravel(), locationSpoofed, customerCount
        );

        String auditSig = computeHmacSignature(request.deviceId() + ":" + request.customerId() + ":" + assessment.trustScore());

        DeviceIntelligenceEntity entity = new DeviceIntelligenceEntity();
        entity.setDeviceId(request.deviceId());
        entity.setCustomerId(request.customerId());
        entity.setDeviceFingerprint(request.deviceFingerprint());
        entity.setBrowserFingerprint(request.browserFingerprint());
        entity.setCanvasHash(request.canvasHash());
        entity.setWebglHash(request.webglHash());
        entity.setAudioHash(request.audioHash());
        entity.setOs(request.os());
        entity.setBrowserName(request.browserName());
        entity.setBrowserVersion(request.browserVersion());
        entity.setDeviceModel(request.deviceModel());
        entity.setScreenResolution(request.screenResolution());
        entity.setEmulator(request.isEmulator());
        entity.setRootedOrJailbroken(request.isRootedOrJailbroken());
        entity.setDebuggerAttached(request.isDebuggerAttached());
        entity.setHookingDetected(request.isHookingDetected());
        entity.setIpAddress(request.ipAddress());
        entity.setIpCountry(request.ipCountry());
        entity.setIpCity(request.ipCity());
        entity.setIpRegion(request.ipRegion());
        entity.setIpLatitude(request.ipLatitude());
        entity.setIpLongitude(request.ipLongitude());
        entity.setIsp(request.isp());
        entity.setAsn(request.asn());
        entity.setProxyOrVpn(request.isProxyOrVpn());
        entity.setTor(request.isTor());
        entity.setDatacenterIp(request.isDatacenterIp());
        entity.setAutomation(request.isAutomation());
        entity.setGpsLatitude(request.gpsLatitude());
        entity.setGpsLongitude(request.gpsLongitude());
        entity.setGpsAccuracyMeters(request.gpsAccuracyMeters());
        entity.setMockLocation(request.isMockLocation());
        entity.setLocationSpoofingDetected(locationSpoofed);
        entity.setImpossibleTravelDetected(calc.isImpossibleTravel());
        entity.setImpossibleTravelSpeedKmh(calc.velocityKmh());
        entity.setMultiAccountingRisk(assessment.multiAccountingRisk());
        entity.setAssociatedCustomerCount(customerCount);
        entity.setDeviceTrustScore(assessment.trustScore());
        entity.setRiskRating(assessment.riskRating());
        entity.setRecommendation(assessment.recommendation());
        entity.setAuditSignature(auditSig);

        DeviceIntelligenceEntity saved = deviceIntelligenceRepository.save(entity);

        // Publish Kafka Events
        PlatformEvent telemetryEvent = PlatformEvent.create(
                "compliance-service",
                request.customerId(),
                UUID.randomUUID().toString(),
                "compliance.device.telemetry_recorded",
                Map.of(
                        "deviceId", request.deviceId(),
                        "trustScore", assessment.trustScore(),
                        "riskRating", assessment.riskRating(),
                        "recommendation", assessment.recommendation()
                )
        );
        deviceEventPublisher.publishTelemetryRecorded(telemetryEvent);

        if (calc.isImpossibleTravel()) {
            PlatformEvent travelEvent = PlatformEvent.create(
                    "compliance-service",
                    request.customerId(),
                    UUID.randomUUID().toString(),
                    "compliance.device.impossible_travel_detected",
                    Map.of(
                            "deviceId", request.deviceId(),
                            "speedKmh", calc.velocityKmh(),
                            "recommendation", assessment.recommendation()
                    )
            );
            deviceEventPublisher.publishImpossibleTravel(travelEvent);
        }

        if (assessment.tamperingDetected()) {
            PlatformEvent tamperEvent = PlatformEvent.create(
                    "compliance-service",
                    request.customerId(),
                    UUID.randomUUID().toString(),
                    "compliance.device.tampering_detected",
                    Map.of(
                            "deviceId", request.deviceId(),
                            "isEmulator", request.isEmulator(),
                            "isRooted", request.isRootedOrJailbroken(),
                            "isHooking", request.isHookingDetected()
                    )
            );
            deviceEventPublisher.publishTamperingDetected(tamperEvent);
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DeviceRiskEvaluationDto evaluateDeviceRisk(DeviceTelemetryRequest request) {
        int customerCount = resolveAssociatedCustomerCount(request.deviceFingerprint(), request.customerId());
        boolean locationSpoofed = haversineGeoEngine.isLocationSpoofed(
                request.ipLatitude(), request.ipLongitude(),
                request.gpsLatitude(), request.gpsLongitude(),
                request.isMockLocation()
        );

        HaversineGeoEngine.VelocityCalculation calc = calculateTravelVelocity(
                request.customerId(), request.ipLatitude(), request.ipLongitude(), LocalDateTime.now()
        );

        DeviceRiskEngine.DeviceRiskAssessment assessment = deviceRiskEngine.evaluate(
                request, calc.isImpossibleTravel(), locationSpoofed, customerCount
        );

        String auditSig = computeHmacSignature(request.deviceId() + ":" + request.customerId() + ":" + assessment.trustScore());

        return new DeviceRiskEvaluationDto(
                request.deviceId(),
                request.customerId(),
                assessment.trustScore(),
                assessment.riskRating(),
                assessment.recommendation(),
                assessment.tamperingDetected(),
                assessment.networkRiskDetected(),
                assessment.impossibleTravelDetected(),
                assessment.locationSpoofingDetected(),
                assessment.multiAccountingRisk(),
                assessment.riskReasons(),
                auditSig,
                LocalDateTime.now()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId) {
        List<DeviceIntelligenceEntity> list = deviceIntelligenceRepository.findByCustomerId(customerId);
        List<DeviceIntelligenceDto> dtos = new ArrayList<>();
        for (DeviceIntelligenceEntity e : list) {
            dtos.add(mapToDto(e));
        }
        return dtos;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceIntelligenceDto> getDeviceTelemetryByDeviceId(String deviceId) {
        List<DeviceIntelligenceEntity> list = deviceIntelligenceRepository.findByDeviceId(deviceId);
        List<DeviceIntelligenceDto> dtos = new ArrayList<>();
        for (DeviceIntelligenceEntity e : list) {
            dtos.add(mapToDto(e));
        }
        return dtos;
    }

    @Override
    @Transactional(readOnly = true)
    public ImpossibleTravelResultDto checkImpossibleTravel(
            String customerId,
            Double newLat,
            Double newLon,
            LocalDateTime timestamp
    ) {
        LocalDateTime checkTime = timestamp != null ? timestamp : LocalDateTime.now();
        if (newLat == null || newLon == null) {
            return new ImpossibleTravelResultDto(
                    customerId,
                    "UNKNOWN", "UNKNOWN", null, null,
                    "UNKNOWN", "UNKNOWN", newLat, newLon,
                    0.0, 0.0, 0.0,
                    false, false, "LOW", "ALLOW", checkTime
            );
        }

        Optional<DeviceIntelligenceEntity> prevOpt = deviceIntelligenceRepository
                .findTopByCustomerIdOrderByCreatedAtDesc(customerId);

        if (prevOpt.isEmpty()) {
            return new ImpossibleTravelResultDto(
                    customerId,
                    "UNKNOWN", "UNKNOWN", null, null,
                    "CURRENT", "CURRENT", newLat, newLon,
                    0.0, 0.0, 0.0,
                    false, false, "LOW", "ALLOW", checkTime
            );
        }

        DeviceIntelligenceEntity prev = prevOpt.get();
        Double prevLat = prev.getIpLatitude() != null ? prev.getIpLatitude() : 0.0;
        Double prevLon = prev.getIpLongitude() != null ? prev.getIpLongitude() : 0.0;
        LocalDateTime prevTime = prev.getCreatedAt() != null ? prev.getCreatedAt() : checkTime.minusHours(1);

        HaversineGeoEngine.VelocityCalculation calc = haversineGeoEngine.calculateVelocity(
                prevLat, prevLon, prevTime,
                newLat, newLon, checkTime
        );

        String rating = calc.isImpossibleTravel() ? "CRITICAL" : "LOW";
        String recommendation = calc.isImpossibleTravel() ? "STEP_UP_BIOMETRIC" : "ALLOW";

        return new ImpossibleTravelResultDto(
                customerId,
                prev.getIpCountry() != null ? prev.getIpCountry() : "UNKNOWN",
                prev.getIpCity() != null ? prev.getIpCity() : "UNKNOWN",
                prevLat,
                prevLon,
                "CURRENT",
                "CURRENT",
                newLat,
                newLon,
                calc.distanceKm(),
                calc.elapsedHours(),
                calc.velocityKmh(),
                calc.isImpossibleTravel(),
                false,
                rating,
                recommendation,
                checkTime
        );
    }

    private HaversineGeoEngine.VelocityCalculation calculateTravelVelocity(
            String customerId,
            Double currentLat,
            Double currentLon,
            LocalDateTime currentTime
    ) {
        if (currentLat == null || currentLon == null) {
            return new HaversineGeoEngine.VelocityCalculation(0.0, 0.0, 0.0, false);
        }

        Optional<DeviceIntelligenceEntity> previousOpt = deviceIntelligenceRepository
                .findTopByCustomerIdOrderByCreatedAtDesc(customerId);

        if (previousOpt.isPresent()) {
            DeviceIntelligenceEntity prev = previousOpt.get();
            if (prev.getIpLatitude() != null && prev.getIpLongitude() != null) {
                LocalDateTime prevTime = prev.getCreatedAt() != null ? prev.getCreatedAt() : currentTime.minusMinutes(1);
                return haversineGeoEngine.calculateVelocity(
                        prev.getIpLatitude(), prev.getIpLongitude(), prevTime,
                        currentLat, currentLon, currentTime
                );
            }
        }

        return new HaversineGeoEngine.VelocityCalculation(0.0, 0.0, 0.0, false);
    }

    private int resolveAssociatedCustomerCount(String deviceFingerprint, String currentCustomerId) {
        if (deviceFingerprint == null || deviceFingerprint.isBlank()) {
            return 1;
        }
        List<DeviceIntelligenceEntity> matches = deviceIntelligenceRepository.findByDeviceFingerprint(deviceFingerprint);
        Set<String> uniqueCustomers = new HashSet<>();
        for (DeviceIntelligenceEntity e : matches) {
            uniqueCustomers.add(e.getCustomerId());
        }
        uniqueCustomers.add(currentCustomerId);
        return uniqueCustomers.size();
    }

    private DeviceIntelligenceDto mapToDto(DeviceIntelligenceEntity entity) {
        return new DeviceIntelligenceDto(
                entity.getDeviceId(),
                entity.getCustomerId(),
                entity.getDeviceFingerprint(),
                entity.getBrowserFingerprint(),
                entity.getCanvasHash(),
                entity.getWebglHash(),
                entity.getAudioHash(),
                entity.getOs(),
                entity.getBrowserName(),
                entity.getBrowserVersion(),
                entity.getDeviceModel(),
                entity.getScreenResolution(),
                entity.isEmulator(),
                entity.isRootedOrJailbroken(),
                entity.isDebuggerAttached(),
                entity.isHookingDetected(),
                entity.getIpAddress(),
                entity.getIpCountry(),
                entity.getIpCity(),
                entity.getIpRegion(),
                entity.getIpLatitude(),
                entity.getIpLongitude(),
                entity.getIsp(),
                entity.getAsn(),
                entity.isProxyOrVpn(),
                entity.isTor(),
                entity.isDatacenterIp(),
                entity.isAutomation(),
                entity.isLocationSpoofingDetected(),
                entity.isImpossibleTravelDetected(),
                entity.getImpossibleTravelSpeedKmh() != null ? entity.getImpossibleTravelSpeedKmh() : 0.0,
                entity.isMultiAccountingRisk(),
                entity.getAssociatedCustomerCount(),
                entity.getDeviceTrustScore(),
                entity.getRiskRating(),
                entity.getRecommendation(),
                entity.getAuditSignature(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }

    public String computeHmacSignature(String payload, String algorithm) {
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm : "HmacSHA256";
        try {
            Mac mac = Mac.getInstance(algo);
            SecretKeySpec secretKey = new SecretKeySpec("OENEXA-BANKING-DEVICE-KEY-2026".getBytes(StandardCharsets.UTF_8), algo);
            mac.init(secretKey);
            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmacBytes);
        } catch (Exception e) {
            return "SIG-FALLBACK-" + Math.abs(payload.hashCode());
        }
    }

    private String computeHmacSignature(String payload) {
        return computeHmacSignature(payload, "HmacSHA256");
    }
}
