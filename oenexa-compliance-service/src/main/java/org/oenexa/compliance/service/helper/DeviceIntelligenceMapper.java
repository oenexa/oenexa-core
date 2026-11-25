package org.oenexa.compliance.service.helper;

import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Pure DTO mapper component for device intelligence entities.
 */
@Component
public class DeviceIntelligenceMapper {

    public DeviceIntelligenceDto toDto(DeviceIntelligenceEntity entity) {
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
}
