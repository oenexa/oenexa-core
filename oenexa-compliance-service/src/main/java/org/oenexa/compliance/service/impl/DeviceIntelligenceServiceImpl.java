package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.service.DeviceIntelligenceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceIntelligenceServiceImpl implements DeviceIntelligenceService {

    private final DeviceIntelligenceRepository deviceIntelligenceRepository;

    @Override
    @Transactional
    public DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request) {
        int score = 1000;
        if (request.isEmulator()) score -= 300;
        if (request.isRootedOrJailbroken()) score -= 300;
        if (request.isTor()) score -= 250;
        if (request.isAutomation()) score -= 200;
        if (request.isProxyOrVpn()) score -= 150;

        score = Math.max(0, Math.min(1000, score));

        DeviceIntelligenceEntity entity = new DeviceIntelligenceEntity();
        entity.setDeviceId(request.deviceId());
        entity.setCustomerId(request.customerId());
        entity.setDeviceFingerprint(request.deviceFingerprint());
        entity.setBrowserFingerprint(request.browserFingerprint());
        entity.setOs(request.os());
        entity.setEmulator(request.isEmulator());
        entity.setRootedOrJailbroken(request.isRootedOrJailbroken());
        entity.setProxyOrVpn(request.isProxyOrVpn());
        entity.setTor(request.isTor());
        entity.setAutomation(request.isAutomation());
        entity.setDeviceTrustScore(score);

        DeviceIntelligenceEntity saved = deviceIntelligenceRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId) {
        return deviceIntelligenceRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    private DeviceIntelligenceDto mapToDto(DeviceIntelligenceEntity entity) {
        return new DeviceIntelligenceDto(
                entity.getDeviceId(),
                entity.getCustomerId(),
                entity.getDeviceFingerprint(),
                entity.getBrowserFingerprint(),
                entity.getOs(),
                entity.isEmulator(),
                entity.isRootedOrJailbroken(),
                entity.isProxyOrVpn(),
                entity.isTor(),
                entity.isAutomation(),
                entity.getDeviceTrustScore(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }
}
