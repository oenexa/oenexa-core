package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "device_intelligence")
public class DeviceIntelligenceEntity extends AuditableEntity {

    @Column(name = "device_id", nullable = false)
    private String deviceId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(name = "device_fingerprint", length = 128)
    private String deviceFingerprint;

    @Column(name = "browser_fingerprint", length = 128)
    private String browserFingerprint;

    @Column(name = "canvas_hash", length = 128)
    private String canvasHash;

    @Column(name = "webgl_hash", length = 128)
    private String webglHash;

    @Column(name = "audio_hash", length = 128)
    private String audioHash;

    @Column(name = "os", length = 50)
    private String os;

    @Column(name = "browser_name", length = 50)
    private String browserName;

    @Column(name = "browser_version", length = 50)
    private String browserVersion;

    @Column(name = "device_model", length = 100)
    private String deviceModel;

    @Column(name = "screen_resolution", length = 50)
    private String screenResolution;

    @Column(name = "is_emulator")
    private boolean isEmulator = false;

    @Column(name = "is_rooted_or_jailbroken")
    private boolean isRootedOrJailbroken = false;

    @Column(name = "is_debugger_attached")
    private boolean isDebuggerAttached = false;

    @Column(name = "is_hooking_detected")
    private boolean isHookingDetected = false;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "ip_country", length = 10)
    private String ipCountry;

    @Column(name = "ip_city", length = 100)
    private String ipCity;

    @Column(name = "ip_region", length = 100)
    private String ipRegion;

    @Column(name = "ip_latitude")
    private Double ipLatitude;

    @Column(name = "ip_longitude")
    private Double ipLongitude;

    @Column(name = "isp", length = 150)
    private String isp;

    @Column(name = "asn", length = 50)
    private String asn;

    @Column(name = "is_proxy_or_vpn")
    private boolean isProxyOrVpn = false;

    @Column(name = "is_tor")
    private boolean isTor = false;

    @Column(name = "is_datacenter_ip")
    private boolean isDatacenterIp = false;

    @Column(name = "is_automation")
    private boolean isAutomation = false;

    @Column(name = "gps_latitude")
    private Double gpsLatitude;

    @Column(name = "gps_longitude")
    private Double gpsLongitude;

    @Column(name = "gps_accuracy_meters")
    private Double gpsAccuracyMeters;

    @Column(name = "is_mock_location")
    private boolean isMockLocation = false;

    @Column(name = "location_spoofing_detected")
    private boolean locationSpoofingDetected = false;

    @Column(name = "impossible_travel_detected")
    private boolean impossibleTravelDetected = false;

    @Column(name = "impossible_travel_speed_kmh")
    private Double impossibleTravelSpeedKmh = 0.0;

    @Column(name = "multi_accounting_risk")
    private boolean multiAccountingRisk = false;

    @Column(name = "associated_customer_count")
    private int associatedCustomerCount = 1;

    @Column(name = "device_trust_score")
    private int deviceTrustScore = 1000;

    @Column(name = "risk_rating", length = 20)
    private String riskRating = "LOW";

    @Column(name = "recommendation", length = 50)
    private String recommendation = "ALLOW";

    @Column(name = "audit_signature", length = 128)
    private String auditSignature;

    public DeviceIntelligenceEntity() {
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getDeviceFingerprint() { return deviceFingerprint; }
    public void setDeviceFingerprint(String deviceFingerprint) { this.deviceFingerprint = deviceFingerprint; }

    public String getBrowserFingerprint() { return browserFingerprint; }
    public void setBrowserFingerprint(String browserFingerprint) { this.browserFingerprint = browserFingerprint; }

    public String getCanvasHash() { return canvasHash; }
    public void setCanvasHash(String canvasHash) { this.canvasHash = canvasHash; }

    public String getWebglHash() { return webglHash; }
    public void setWebglHash(String webglHash) { this.webglHash = webglHash; }

    public String getAudioHash() { return audioHash; }
    public void setAudioHash(String audioHash) { this.audioHash = audioHash; }

    public String getOs() { return os; }
    public void setOs(String os) { this.os = os; }

    public String getBrowserName() { return browserName; }
    public void setBrowserName(String browserName) { this.browserName = browserName; }

    public String getBrowserVersion() { return browserVersion; }
    public void setBrowserVersion(String browserVersion) { this.browserVersion = browserVersion; }

    public String getDeviceModel() { return deviceModel; }
    public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }

    public String getScreenResolution() { return screenResolution; }
    public void setScreenResolution(String screenResolution) { this.screenResolution = screenResolution; }

    public boolean isEmulator() { return isEmulator; }
    public void setEmulator(boolean emulator) { isEmulator = emulator; }

    public boolean isRootedOrJailbroken() { return isRootedOrJailbroken; }
    public void setRootedOrJailbroken(boolean rootedOrJailbroken) { isRootedOrJailbroken = rootedOrJailbroken; }

    public boolean isDebuggerAttached() { return isDebuggerAttached; }
    public void setDebuggerAttached(boolean debuggerAttached) { isDebuggerAttached = debuggerAttached; }

    public boolean isHookingDetected() { return isHookingDetected; }
    public void setHookingDetected(boolean hookingDetected) { isHookingDetected = hookingDetected; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getIpCountry() { return ipCountry; }
    public void setIpCountry(String ipCountry) { this.ipCountry = ipCountry; }

    public String getIpCity() { return ipCity; }
    public void setIpCity(String ipCity) { this.ipCity = ipCity; }

    public String getIpRegion() { return ipRegion; }
    public void setIpRegion(String ipRegion) { this.ipRegion = ipRegion; }

    public Double getIpLatitude() { return ipLatitude; }
    public void setIpLatitude(Double ipLatitude) { this.ipLatitude = ipLatitude; }

    public Double getIpLongitude() { return ipLongitude; }
    public void setIpLongitude(Double ipLongitude) { this.ipLongitude = ipLongitude; }

    public String getIsp() { return isp; }
    public void setIsp(String isp) { this.isp = isp; }

    public String getAsn() { return asn; }
    public void setAsn(String asn) { this.asn = asn; }

    public boolean isProxyOrVpn() { return isProxyOrVpn; }
    public void setProxyOrVpn(boolean proxyOrVpn) { isProxyOrVpn = proxyOrVpn; }

    public boolean isTor() { return isTor; }
    public void setTor(boolean tor) { isTor = tor; }

    public boolean isDatacenterIp() { return isDatacenterIp; }
    public void setDatacenterIp(boolean datacenterIp) { isDatacenterIp = datacenterIp; }

    public boolean isAutomation() { return isAutomation; }
    public void setAutomation(boolean automation) { isAutomation = automation; }

    public Double getGpsLatitude() { return gpsLatitude; }
    public void setGpsLatitude(Double gpsLatitude) { this.gpsLatitude = gpsLatitude; }

    public Double getGpsLongitude() { return gpsLongitude; }
    public void setGpsLongitude(Double gpsLongitude) { this.gpsLongitude = gpsLongitude; }

    public Double getGpsAccuracyMeters() { return gpsAccuracyMeters; }
    public void setGpsAccuracyMeters(Double gpsAccuracyMeters) { this.gpsAccuracyMeters = gpsAccuracyMeters; }

    public boolean isMockLocation() { return isMockLocation; }
    public void setMockLocation(boolean mockLocation) { isMockLocation = mockLocation; }

    public boolean isLocationSpoofingDetected() { return locationSpoofingDetected; }
    public void setLocationSpoofingDetected(boolean locationSpoofingDetected) { this.locationSpoofingDetected = locationSpoofingDetected; }

    public boolean isImpossibleTravelDetected() { return impossibleTravelDetected; }
    public void setImpossibleTravelDetected(boolean impossibleTravelDetected) { this.impossibleTravelDetected = impossibleTravelDetected; }

    public Double getImpossibleTravelSpeedKmh() { return impossibleTravelSpeedKmh; }
    public void setImpossibleTravelSpeedKmh(Double impossibleTravelSpeedKmh) { this.impossibleTravelSpeedKmh = impossibleTravelSpeedKmh; }

    public boolean isMultiAccountingRisk() { return multiAccountingRisk; }
    public void setMultiAccountingRisk(boolean multiAccountingRisk) { this.multiAccountingRisk = multiAccountingRisk; }

    public int getAssociatedCustomerCount() { return associatedCustomerCount; }
    public void setAssociatedCustomerCount(int associatedCustomerCount) { this.associatedCustomerCount = associatedCustomerCount; }

    public int getDeviceTrustScore() { return deviceTrustScore; }
    public void setDeviceTrustScore(int deviceTrustScore) { this.deviceTrustScore = deviceTrustScore; }

    public String getRiskRating() { return riskRating; }
    public void setRiskRating(String riskRating) { this.riskRating = riskRating; }

    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }
}
