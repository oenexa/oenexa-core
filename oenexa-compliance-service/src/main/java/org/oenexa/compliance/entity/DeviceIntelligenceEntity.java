package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "device_intelligence")
@Getter
@Setter
@NoArgsConstructor
public class DeviceIntelligenceEntity extends AuditableEntity {

    @Column(name = "device_id", nullable = false)
    private String deviceId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "device_fingerprint", length = 128)
    private String deviceFingerprint;

    @Column(name = "browser_fingerprint", length = 128)
    private String browserFingerprint;

    @Column(name = "os", length = 50)
    private String os;

    @Column(name = "is_emulator")
    private boolean isEmulator = false;

    @Column(name = "is_rooted_or_jailbroken")
    private boolean isRootedOrJailbroken = false;

    @Column(name = "is_proxy_or_vpn")
    private boolean isProxyOrVpn = false;

    @Column(name = "is_tor")
    private boolean isTor = false;

    @Column(name = "is_automation")
    private boolean isAutomation = false;

    @Column(name = "device_trust_score")
    private int deviceTrustScore = 1000;
}
