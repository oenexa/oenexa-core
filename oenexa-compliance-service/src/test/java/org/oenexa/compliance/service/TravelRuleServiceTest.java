package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.entity.TravelRuleTransferEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeBlockchainComplianceEventPublisher;
import org.oenexa.compliance.service.fake.FakeTravelRuleRepositories.FakeCounterpartyVaspRepository;
import org.oenexa.compliance.service.fake.FakeTravelRuleRepositories.FakeTravelRuleTransferRepository;
import org.oenexa.compliance.service.impl.TravelRuleServiceImpl;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TravelRuleServiceTest {

    private TravelRuleServiceImpl service;
    private FakeTravelRuleTransferRepository transferRepo;
    private FakeCounterpartyVaspRepository vaspRepo;
    private TravelRuleEngine travelRuleEngine;
    private FakeBlockchainComplianceEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        transferRepo = new FakeTravelRuleTransferRepository();
        vaspRepo = new FakeCounterpartyVaspRepository();
        travelRuleEngine = new TravelRuleEngine();
        publisher = new FakeBlockchainComplianceEventPublisher();
        service = new TravelRuleServiceImpl(transferRepo, vaspRepo, travelRuleEngine, publisher);
        service.initVaspDirectory();
    }

    @Test
    @DisplayName("Given initVaspDirectory, When executed, Then standard default VASPs are seeded")
    void testInitVaspDirectory() {
        List<CounterpartyVaspDto> vasps = service.listVasps();
        assertThat(vasps).isNotEmpty();
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-COINBASE"));
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-BINANCE"));
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-GARANTEX"));

        // Running again shouldn't duplicate
        int size = vasps.size();
        service.initVaspDirectory();
        assertThat(service.listVasps()).hasSize(size);
    }

    @Test
    @DisplayName("Given valid transfer request to licensed VASP, When initiateTravelRule called, Then transfer created and VASP_VERIFIED")
    void testInitiateTravelRule_Success() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx1", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"),
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);

        assertThat(dto.transferId()).startsWith("TR-");
        assertThat(dto.status()).isEqualTo(TravelRuleStatus.VASP_VERIFIED);
        assertThat(dto.originatorVaspName()).containsIgnoringCase("OENEXA");
        assertThat(dto.beneficiaryVaspName()).containsIgnoringCase("Coinbase");
        assertThat(dto.auditSignature()).isNotNull();
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer with null transactionHash and unknown originator VASP, When initiateTravelRule called, Then safe fallbacks used")
    void testInitiateTravelRule_NullTxHashAndUnknownOriginatorVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                null, "ETH", "USDT", new BigDecimal("200.0"), new BigDecimal("200.0"),
                "c-x", "Alice", "0xalice", null, null, null, null, "VASP-GHOST",
                "Bob", "0xbob", null, "VASP-COINBASE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);
        assertThat(dto.originatorVaspName()).containsIgnoringCase("Unknown");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer with unknown beneficiary VASP, When initiateTravelRule called, Then status is REJECTED and beneName is UNKNOWN")
    void testInitiateTravelRule_UnknownBeneficiaryVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx-unknown-bene", "ETH", "USDT", new BigDecimal("2000.0"), new BigDecimal("2000.0"),
                "c-y", "Alice", "0xalice", null, null, null, null, "VASP-OENEXA",
                "Bob", "0xbob", null, "VASP-UNKNOWN-BENE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);
        assertThat(dto.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dto.beneficiaryVaspName()).isEqualTo("UNKNOWN");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer to sanctioned VASP, When initiateTravelRule called, Then transfer REJECTED")
    void testInitiateTravelRule_Rejected() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", new BigDecimal("10000.0"), new BigDecimal("10000.0"),
                "c-2", "Eve Hacker", "0xeve", "Unknown", "RU", "N/A", "PASSPORT", "VASP-OENEXA",
                "Garantex User", "0xgarantex", "RU", "VASP-GARANTEX"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);

        assertThat(dto.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dto.rejectionReason()).contains("SANCTIONED");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given initiated transfer, When verifyTravelRule called with APPROVE, Then status is COMPLETED")
    void testVerifyTravelRule_Approve() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx3", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"),
                "c-3", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        TravelRuleVerificationRequest verReq = new TravelRuleVerificationRequest(
                initiated.transferId(), "APPROVE", "Compliance approved"
        );
        TravelRuleTransferDto verified = service.verifyTravelRule(verReq);

        assertThat(verified.status()).isEqualTo(TravelRuleStatus.COMPLETED);
        assertThat(publisher.travelCompletedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given initiated transfer, When verifyTravelRule called with REJECT, Then status is REJECTED")
    void testVerifyTravelRule_Reject() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx4", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"),
                "c-4", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        // Reject with explicit notes
        TravelRuleVerificationRequest verReq1 = new TravelRuleVerificationRequest(
                initiated.transferId(), "REJECT", "Suspicious KYC profile"
        );
        TravelRuleTransferDto verified1 = service.verifyTravelRule(verReq1);
        assertThat(verified1.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(verified1.rejectionReason()).isEqualTo("Suspicious KYC profile");

        // Reject with null notes
        TravelRuleVerificationRequest verReq2 = new TravelRuleVerificationRequest(
                initiated.transferId(), "REJECT", null
        );
        TravelRuleTransferDto verified2 = service.verifyTravelRule(verReq2);
        assertThat(verified2.rejectionReason()).isEqualTo("Rejected by compliance officer");
    }

    @Test
    @DisplayName("Given non-existent transferId, When verifyTravelRule called, Then IllegalArgumentException is thrown")
    void testVerifyTravelRule_NotFound() {
        TravelRuleVerificationRequest req = new TravelRuleVerificationRequest("TR-NONEXISTENT", "APPROVE", null);
        assertThatThrownBy(() -> service.verifyTravelRule(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Travel rule transfer not found");
    }

    @Test
    @DisplayName("Given transferId, When getTransfer called, Then details returned or exception if not found")
    void testGetTransfer() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx5", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"),
                "c-5", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        TravelRuleTransferDto fetched = service.getTransfer(initiated.transferId());
        assertThat(fetched.transferId()).isEqualTo(initiated.transferId());

        assertThatThrownBy(() -> service.getTransfer("TR-UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Given vaspId, When getVasp called, Then vasp returned or fallback")
    void testGetVasp() {
        CounterpartyVaspDto coinbase = service.getVasp("VASP-COINBASE");
        assertThat(coinbase.name()).isEqualTo("Coinbase");
        assertThat(coinbase.licensingStatus()).isEqualTo(VaspLicensingStatus.LICENSED);

        CounterpartyVaspDto unknown = service.getVasp("VASP-GHOST");
        assertThat(unknown.name()).isEqualTo("Unknown VASP");
        assertThat(unknown.licensingStatus()).isEqualTo(VaspLicensingStatus.UNLICENSED);
    }

    @Test
    @DisplayName("Given new VaspDto, When registerVasp called, Then vasp is saved and retrieved")
    void testRegisterVasp() {
        CounterpartyVaspDto custom = new CounterpartyVaspDto(
                "VASP-CUSTOM", "Custom VASP", "Custom VASP AG", "LEI-CUSTOM-1", "DE",
                null, 85, null, false, "https://api.custom.de"
        );

        CounterpartyVaspDto registered = service.registerVasp(custom);
        assertThat(registered.vaspId()).isEqualTo("VASP-CUSTOM");
        assertThat(registered.licensingStatus()).isEqualTo(VaspLicensingStatus.LICENSED);
        assertThat(registered.travelRuleProtocol()).isEqualTo(TravelRuleProtocol.TRISA);

        // Update
        CounterpartyVaspDto update = new CounterpartyVaspDto(
                "VASP-CUSTOM", "Custom VASP Updated", "Custom VASP AG", "LEI-CUSTOM-1", "DE",
                VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, "https://api.custom.de"
        );
        CounterpartyVaspDto updated = service.registerVasp(update);
        assertThat(updated.name()).isEqualTo("Custom VASP Updated");
    }

    @Test
    @DisplayName("Given transfer with null dates in entity, When mapTransferToDto executed, Then safe defaults are used")
    void testMapTransferToDto_NullDates() {
        transferRepo.autoSetDates = false;
        TravelRuleTransferEntity e = new TravelRuleTransferEntity();
        e.setTransferId("TR-NULL-DATES");
        e.setOriginatorCustomerId("c-null");
        e.setOriginatorLegalName("Null Legal");
        e.setOriginatorAccountOrWallet("0xnull");
        e.setOriginatorVaspId("VASP-OENEXA");
        e.setBeneficiaryLegalName("Bene Null");
        e.setBeneficiaryAccountOrWallet("0xbene");
        e.setBeneficiaryVaspId("VASP-COINBASE");
        e.setNetwork("ETH");
        e.setAssetSymbol("ETH");
        e.setAmount(new BigDecimal("1.0"));
        e.setUsdValue(new BigDecimal("2000.0"));
        e.setCreatedAt(null);
        e.setUpdatedAt(null);
        transferRepo.save(e);
        transferRepo.autoSetDates = true;

        TravelRuleTransferDto fetched = service.getTransfer("TR-NULL-DATES");
        assertThat(fetched.createdAt()).isNotNull();
        assertThat(fetched.updatedAt()).isNotNull();
    }
}
