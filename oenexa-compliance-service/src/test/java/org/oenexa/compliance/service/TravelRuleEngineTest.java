package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TravelRuleEngineTest {

    private TravelRuleEngine engine;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        engine = new TravelRuleEngine();
    }

    @Test
    @DisplayName("Given transfer below $1000 threshold or null usdValue, When evaluated, Then exempt from travel rule and ACCEPTED")
    void testBelowThresholdTransfer() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx1", "ETH", "USDT", new BigDecimal("500.0"), new BigDecimal("500.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-2"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto bene = new CounterpartyVaspDto("VASP-2", "VASP2", "VASP 2 Ltd", "LEI2", "GB", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision decision = engine.evaluateTransfer(req, orig, bene);

        assertThat(decision.requiresTravelRule()).isFalse();
        assertThat(decision.isApproved()).isTrue();
        assertThat(decision.status()).isEqualTo(TravelRuleStatus.ACCEPTED);
        assertThat(decision.auditSignature()).isNotNull();

        assertThat(engine.requiresTravelRule(null)).isFalse();
    }

    @Test
    @DisplayName("Given transfer >= $1000 with missing mandatory fields, When evaluated, Then REJECTED with missing fields reason")
    void testMissingMandatoryFields() {
        TravelRuleInitiateRequest reqMissingOrigName = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-2"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto bene = new CounterpartyVaspDto("VASP-2", "VASP2", "VASP 2 Ltd", "LEI2", "GB", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision dec = engine.evaluateTransfer(reqMissingOrigName, orig, bene);
        assertThat(dec.requiresTravelRule()).isTrue();
        assertThat(dec.isApproved()).isFalse();
        assertThat(dec.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dec.rejectionReason()).contains("MISSING_MANDATORY_IVMS101_FIELDS");

        // Missing originator account
        TravelRuleInitiateRequest reqMissingOrigAccount = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice", "   ", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-2"
        );
        assertThat(engine.evaluateTransfer(reqMissingOrigAccount, orig, bene).isApproved()).isFalse();

        // Missing beneficiary name
        TravelRuleInitiateRequest reqMissingBeneName = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                null, "0xbob", "GB", "VASP-2"
        );
        assertThat(engine.evaluateTransfer(reqMissingBeneName, orig, bene).isApproved()).isFalse();

        // Missing beneficiary account
        TravelRuleInitiateRequest reqMissingBeneAccount = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob", null, "GB", "VASP-2"
        );
        assertThat(engine.evaluateTransfer(reqMissingBeneAccount, orig, bene).isApproved()).isFalse();
    }

    @Test
    @DisplayName("Given null beneficiary VASP, When evaluated, Then REJECTED with unknown VASP")
    void testUnknownBeneficiaryVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx3", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-UNKNOWN"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision dec = engine.evaluateTransfer(req, orig, null);
        assertThat(dec.isApproved()).isFalse();
        assertThat(dec.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dec.rejectionReason()).contains("UNKNOWN_BENEFICIARY_VASP");
    }

    @Test
    @DisplayName("Given sanctioned beneficiary VASP or sanctioned country, When evaluated, Then REJECTED with sanction reason")
    void testSanctionedBeneficiaryVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx4", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "RU", "VASP-SANCTIONED"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto beneSanctioned = new CounterpartyVaspDto("VASP-SANCTIONED", "Bad VASP", "Bad Entity", null, "RU", VaspLicensingStatus.SANCTIONED, 10, TravelRuleProtocol.TRISA, true, null);

        TravelRuleEngine.TravelRuleDecision dec = engine.evaluateTransfer(req, orig, beneSanctioned);
        assertThat(dec.isApproved()).isFalse();
        assertThat(dec.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dec.rejectionReason()).contains("SANCTIONED_COUNTERPARTY_VASP");

        // Sanctioned country (North Korea KP)
        CounterpartyVaspDto beneKp = new CounterpartyVaspDto("VASP-KP", "KP VASP", "KP Entity", null, "KP", VaspLicensingStatus.LICENSED, 80, TravelRuleProtocol.TRISA, false, null);
        TravelRuleEngine.TravelRuleDecision decKp = engine.evaluateTransfer(req, orig, beneKp);
        assertThat(decKp.isApproved()).isFalse();
        assertThat(decKp.rejectionReason()).contains("SANCTIONED_COUNTERPARTY_VASP");

        // Null jurisdictionCountry in beneficiaryVasp
        CounterpartyVaspDto beneNullCountry = new CounterpartyVaspDto("VASP-NC", "NC", "NC Entity", null, null, VaspLicensingStatus.LICENSED, 80, TravelRuleProtocol.TRISA, false, null);
        TravelRuleEngine.TravelRuleDecision decNullCountry = engine.evaluateTransfer(req, orig, beneNullCountry);
        assertThat(decNullCountry.isApproved()).isTrue();
    }

    @Test
    @DisplayName("Given unlicensed beneficiary VASP or low compliance score, When evaluated, Then REJECTED")
    void testUnlicensedBeneficiaryVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx5", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-UNLICENSED"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto beneUnlicensed = new CounterpartyVaspDto("VASP-UNLICENSED", "Unlicensed VASP", "Unlicensed Entity", null, "GB", VaspLicensingStatus.UNLICENSED, 80, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision dec = engine.evaluateTransfer(req, orig, beneUnlicensed);
        assertThat(dec.isApproved()).isFalse();
        assertThat(dec.rejectionReason()).contains("NON_COMPLIANT_UNLICENSED_VASP");

        // Low compliance score (< 50)
        CounterpartyVaspDto beneLowScore = new CounterpartyVaspDto("VASP-LOW", "Low VASP", "Low Entity", null, "GB", VaspLicensingStatus.PROVISIONAL, 40, TravelRuleProtocol.TRISA, false, null);
        TravelRuleEngine.TravelRuleDecision decLow = engine.evaluateTransfer(req, orig, beneLowScore);
        assertThat(decLow.isApproved()).isFalse();
        assertThat(decLow.rejectionReason()).contains("NON_COMPLIANT_UNLICENSED_VASP");
    }

    @Test
    @DisplayName("Given compliant licensed VASP transfer >= $1000, When evaluated, Then VASP_VERIFIED and IVMS 101 generated")
    void testCompliantTransfer() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx6", "ETH", "USDT", new BigDecimal("25000.0"), new BigDecimal("25000.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-1",
                "Bob Jones", "0xbob", "GB", "VASP-2"
        );
        CounterpartyVaspDto orig = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto bene = new CounterpartyVaspDto("VASP-2", "VASP2", "VASP 2 Ltd", "LEI2", "GB", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision dec = engine.evaluateTransfer(req, orig, bene);
        assertThat(dec.requiresTravelRule()).isTrue();
        assertThat(dec.isApproved()).isTrue();
        assertThat(dec.status()).isEqualTo(TravelRuleStatus.VASP_VERIFIED);
        assertThat(dec.ivms101Payload()).contains("Alice Smith");
        assertThat(dec.ivms101Payload()).contains("Bob Jones");
        assertThat(dec.auditSignature()).isNotNull();

        // Test with optional fields null in request to cover fallback branches in buildIvms101Payload
        TravelRuleInitiateRequest reqNullOptionals = new TravelRuleInitiateRequest(
                "0xtx7", "ETH", "ETH", new BigDecimal("10.0"), new BigDecimal("20000.0"),
                "c-2", "Charlie", "0xcharlie", null, null, null, null, "VASP-1",
                "David", "0xdavid", null, "VASP-2"
        );
        CounterpartyVaspDto origNullLei = new CounterpartyVaspDto("VASP-1", "VASP1", "VASP 1 LLC", null, "US", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);
        CounterpartyVaspDto beneNullLei = new CounterpartyVaspDto("VASP-2", "VASP2", "VASP 2 Ltd", null, "GB", VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, null);

        TravelRuleEngine.TravelRuleDecision decNulls = engine.evaluateTransfer(reqNullOptionals, origNullLei, beneNullLei);
        assertThat(decNulls.isApproved()).isTrue();
        assertThat(decNulls.ivms101Payload()).contains("UNKNOWN");
        assertThat(decNulls.ivms101Payload()).contains("VASP 1 LLC");

        // origVasp == null branch
        TravelRuleEngine.TravelRuleDecision decOrigNull = engine.evaluateTransfer(reqNullOptionals, null, beneNullLei);
        assertThat(decOrigNull.isApproved()).isTrue();
        assertThat(decOrigNull.ivms101Payload()).contains("OENEXA TRUSTED VASP");
    }

    @Test
    @DisplayName("Given computeSignature, When called with valid, blank, null and invalid algorithm, Then fails closed on invalid")
    void testComputeSignature() {
        String valid = engine.computeSignature("test");
        assertThat(valid).isNotBlank();

        String blankAlgo = engine.computeSignature("test", "   ");
        assertThat(blankAlgo).isNotBlank();

        String nullAlgo = engine.computeSignature("test", null);
        assertThat(nullAlgo).isNotBlank();

        assertThatThrownBy(() -> engine.computeSignature("test", "INVALID_ALGORITHM_XYZ"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Compliance HMAC signing failed");
    }

    @Test
    @DisplayName("Given TravelRule enums, When accessed, Then all getters work")
    void testTravelRuleEnums() {
        for (TravelRuleStatus status : TravelRuleStatus.values()) {
            assertThat(status.getDescription()).isNotBlank();
        }
        for (VaspLicensingStatus lic : VaspLicensingStatus.values()) {
            assertThat(lic.getDescription()).isNotBlank();
        }
        for (TravelRuleProtocol proto : TravelRuleProtocol.values()) {
            assertThat(proto.getDescription()).isNotBlank();
        }
    }
}
