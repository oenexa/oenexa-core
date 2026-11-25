package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.BlockchainClusterType;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.ComplianceAction;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.TravelRuleService;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class BlockchainComplianceControllerTest {

    private BlockchainComplianceController controller;
    private FakeBlockchainComplianceService blockchainService;
    private FakeTravelRuleService travelRuleService;

    @BeforeEach
    void setUp() {
        blockchainService = new FakeBlockchainComplianceService();
        travelRuleService = new FakeTravelRuleService();
        controller = new BlockchainComplianceController(blockchainService, travelRuleService);
    }

    @Test
    @DisplayName("Given screening request, When screen or screen-wallet called, Then response matches")
    void testScreenWallet() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x1111222233334444555566667777888899990000", "ETH", false, false, false
        );

        ResponseEntity<ApiResponse<BlockchainScreeningResponse>> resp1 = controller.screenWallet(req);
        assertThat(resp1.getBody().getData().riskScore()).isEqualTo(5);
        assertThat(resp1.getBody().getData().riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);

        ResponseEntity<ApiResponse<BlockchainScreeningResponse>> resp2 = controller.screenWalletDetailed(req);
        assertThat(resp2.getBody().getData().riskScore()).isEqualTo(5);
    }

    @Test
    @DisplayName("Given tx evaluation request, When evaluateTransaction called, Then evaluation response returned")
    void testEvaluateTransaction() {
        OnChainTransactionEvaluationRequest req = new OnChainTransactionEvaluationRequest(
                "0xtx1", "ETH", "USDT", "0xfrom", "0xto", new BigDecimal("50.0"), new BigDecimal("50.0"), "c-1"
        );

        ResponseEntity<ApiResponse<OnChainTransactionEvaluationResponse>> resp = controller.evaluateTransaction(req);
        assertThat(resp.getBody().getData().compositeRiskScore()).isEqualTo(5);
        assertThat(resp.getBody().getData().action()).isEqualTo(ComplianceAction.ALLOW);
    }

    @Test
    @DisplayName("Given walletAddress, When getWalletScreening called, Then screening returned")
    void testGetWalletScreening() {
        ResponseEntity<ApiResponse<BlockchainScreeningResponse>> resp = controller.getWalletScreening("0x1111");
        assertThat(resp.getBody().getData().walletAddress()).isEqualTo("0x1111");
    }

    @Test
    @DisplayName("Given travel rule initiate request, When initiateTravelRule called, Then transfer returned")
    void testInitiateTravelRule() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx1", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"),
                "c-1", "Alice", "0xalice", "123 St", "US", "P1", "PASSPORT", "VASP-1",
                "Bob", "0xbob", "US", "VASP-2"
        );

        ResponseEntity<ApiResponse<TravelRuleTransferDto>> resp = controller.initiateTravelRule(req);
        assertThat(resp.getBody().getData().transferId()).isEqualTo("TR-1");
        assertThat(resp.getBody().getData().status()).isEqualTo(TravelRuleStatus.VASP_VERIFIED);
    }

    @Test
    @DisplayName("Given travel rule verification request, When verifyTravelRule called, Then updated transfer returned")
    void testVerifyTravelRule() {
        TravelRuleVerificationRequest req = new TravelRuleVerificationRequest("TR-1", "APPROVE", "ok");
        ResponseEntity<ApiResponse<TravelRuleTransferDto>> resp = controller.verifyTravelRule(req);
        assertThat(resp.getBody().getData().status()).isEqualTo(TravelRuleStatus.COMPLETED);
    }

    @Test
    @DisplayName("Given transferId, When getTravelRuleTransfer called, Then transfer returned")
    void testGetTravelRuleTransfer() {
        ResponseEntity<ApiResponse<TravelRuleTransferDto>> resp = controller.getTravelRuleTransfer("TR-1");
        assertThat(resp.getBody().getData().transferId()).isEqualTo("TR-1");
    }

    @Test
    @DisplayName("Given vaspId, When getVasp and listVasps called, Then VASP details returned")
    void testVaspEndpoints() {
        ResponseEntity<ApiResponse<CounterpartyVaspDto>> vaspResp = controller.getVasp("VASP-1");
        assertThat(vaspResp.getBody().getData().vaspId()).isEqualTo("VASP-1");

        ResponseEntity<ApiResponse<List<CounterpartyVaspDto>>> listResp = controller.listVasps();
        assertThat(listResp.getBody().getData()).hasSize(1);
    }

    // --- Fake Services for Controller Testing ---

    public static class FakeBlockchainComplianceService implements BlockchainComplianceService {
        @Override
        public BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request) {
            return new BlockchainScreeningResponse(
                    "CHAIN-1", request.walletAddress(), request.network(), 5, BlockchainRiskCategory.LOW,
                    ComplianceAction.ALLOW, BlockchainClusterType.CLEAN_RETAIL, 0.0, 0.0, 1,
                    false, false, false, false, false, "Clean Retail Wallet", "N/A", "SIG-1", LocalDateTime.now()
            );
        }

        @Override
        public OnChainTransactionEvaluationResponse evaluateTransaction(OnChainTransactionEvaluationRequest request) {
            return new OnChainTransactionEvaluationResponse(
                    "TXEVAL-1", request.transactionHash(), request.network(), 5, 5, 5, BlockchainRiskCategory.LOW,
                    ComplianceAction.ALLOW, List.of("Clean"), false, null, "SIG-2", LocalDateTime.now()
            );
        }

        @Override
        public BlockchainScreeningResponse getScreeningByWallet(String walletAddress) {
            return new BlockchainScreeningResponse(
                    "CHAIN-1", walletAddress, "ETH", 5, BlockchainRiskCategory.LOW,
                    ComplianceAction.ALLOW, BlockchainClusterType.CLEAN_RETAIL, 0.0, 0.0, 1,
                    false, false, false, false, false, "Clean Retail Wallet", "N/A", "SIG-1", LocalDateTime.now()
            );
        }
    }

    public static class FakeTravelRuleService implements TravelRuleService {
        @Override
        public TravelRuleTransferDto initiateTravelRule(TravelRuleInitiateRequest request) {
            return new TravelRuleTransferDto(
                    "TR-1", request.transactionHash(), request.network(), request.assetSymbol(),
                    request.amount(), request.usdValue(), request.originatorCustomerId(),
                    request.originatorLegalName(), request.originatorAccountOrWallet(), request.originatorVaspId(), "VASP1",
                    request.beneficiaryLegalName(), request.beneficiaryAccountOrWallet(), request.beneficiaryVaspId(), "VASP2",
                    TravelRuleStatus.VASP_VERIFIED, null, "{}", "SIG-3", LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public TravelRuleTransferDto verifyTravelRule(TravelRuleVerificationRequest request) {
            return new TravelRuleTransferDto(
                    request.transferId(), "0xtx", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"), "c-1",
                    "Alice", "0xalice", "VASP-1", "VASP1", "Bob", "0xbob", "VASP-2", "VASP2",
                    "APPROVE".equalsIgnoreCase(request.decision()) ? TravelRuleStatus.COMPLETED : TravelRuleStatus.REJECTED,
                    null, "{}", "SIG-4", LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public TravelRuleTransferDto getTransfer(String transferId) {
            return new TravelRuleTransferDto(
                    transferId, "0xtx", "ETH", "USDT", new BigDecimal("5000.0"), new BigDecimal("5000.0"), "c-1",
                    "Alice", "0xalice", "VASP-1", "VASP1", "Bob", "0xbob", "VASP-2", "VASP2",
                    TravelRuleStatus.VASP_VERIFIED, null, "{}", "SIG-5", LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public CounterpartyVaspDto getVasp(String vaspId) {
            return new CounterpartyVaspDto(
                    vaspId, "VASP1", "VASP1 LLC", "LEI1", "US", VaspLicensingStatus.LICENSED, 95, TravelRuleProtocol.TRISA, false, "https://api.vasp1.com"
            );
        }

        @Override
        public CounterpartyVaspDto registerVasp(CounterpartyVaspDto dto) {
            return dto;
        }

        @Override
        public List<CounterpartyVaspDto> listVasps() {
            return List.of(getVasp("VASP-1"));
        }
    }
}
