package org.oenexa.asset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.controller.AdminAssetController;
import org.oenexa.asset.controller.AssetController;
import org.oenexa.asset.dto.UpdateContractRequest;
import org.oenexa.asset.dto.UpdateMetadataRequest;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.exception.GlobalAssetExceptionHandler;
import org.oenexa.asset.repository.AssetContractRepository;
import org.oenexa.asset.service.AssetConfigurationHelper;
import org.oenexa.asset.service.AssetDiscoveryService;
import org.oenexa.asset.service.AssetResponseMapper;
import org.oenexa.asset.service.AssetService;
import org.oenexa.asset.service.AssetSupplySyncScheduler;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("oenexa-asset-service: Exception Handler & Controller Full Branch Coverage")
class AssetServiceCoverageBoostTest {

    @Test
    @DisplayName("Given MethodArgumentNotValidException, when handled by GlobalAssetExceptionHandler, then 400 with field details is returned")
    void givenValidationError_whenHandled_thenReturns400WithFieldDetails() throws Exception {
        GlobalAssetExceptionHandler handler = new GlobalAssetExceptionHandler();
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "req");
        binding.addError(new FieldError("req", "symbol", "must not be blank"));

        var method = AssetServiceCoverageBoostTest.class.getDeclaredMethod("dummyEndpoint", String.class);
        var param = new org.springframework.core.MethodParameter(method, 0);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(param, binding);

        var resp = handler.handleValidationErrors(ex);
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("Validation Failed", resp.getBody().get("error"));
    }

    @SuppressWarnings("unused")
    private void dummyEndpoint(String symbol) {
    }

    @Test
    @DisplayName("Given AdminAssetController and AssetController endpoints, when invoked, then delegates cleanly and returns 200 OK")
    void givenControllers_whenInvokingUncoveredEndpoints_thenReturns200Ok() {
        AssetService stubService = (AssetService) Proxy.newProxyInstance(
                AssetService.class.getClassLoader(),
                new Class<?>[]{AssetService.class},
                (p, m, a) -> m.getReturnType().equals(List.class) ? List.of() : null
        );

        AssetStatus status = AssetStatus.values()[0];
        AdminAssetController adminController = new AdminAssetController(stubService);
        assertEquals(HttpStatus.OK, adminController.setWithdrawalStatus("BTC", status).getStatusCode());
        assertEquals(HttpStatus.OK, adminController.setTradingStatus("BTC", status).getStatusCode());
        assertEquals(HttpStatus.OK, adminController.setNetworkDepositStatus("BTC", "BITCOIN", status).getStatusCode());
        assertEquals(HttpStatus.OK, adminController.setNetworkWithdrawalStatus("BTC", "BITCOIN", status).getStatusCode());

        AssetController assetController = new AssetController(stubService);
        assertEquals(HttpStatus.OK, assetController.getActiveAssets().getStatusCode());
        assertEquals(HttpStatus.OK, assetController.getAssetById(1L).getStatusCode());
        assertEquals(HttpStatus.OK, assetController.getAssetFees("BTC").getStatusCode());
        var withdrawResp = assetController.validateWithdrawal("btc", "bitcoin", BigDecimal.ONE);
        assertEquals(HttpStatus.OK, withdrawResp.getStatusCode());
        assertEquals("BTC", withdrawResp.getBody().get("symbol"));

        AssetDiscoveryService stubDiscovery = (AssetDiscoveryService) Proxy.newProxyInstance(
                AssetDiscoveryService.class.getClassLoader(),
                new Class<?>[]{AssetDiscoveryService.class},
                (p, m, a) -> null
        );
        AssetSupplySyncScheduler scheduler = new AssetSupplySyncScheduler(stubDiscovery);
        assertDoesNotThrow(scheduler::scheduledSupplyAndMarketSync);
    }

    @Test
    @DisplayName("Given AssetConfigurationHelper and AssetResponseMapper, when updating contracts, metadata, and mapping null fields, then all branches execute cleanly")
    void givenHelperAndMapper_whenExercisingNullAndUpdateBranches_thenCoversAll() {
        AssetConfigurationHelper helper = new AssetConfigurationHelper();
        AssetEntity asset = AssetEntity.builder()
                .id(1L)
                .symbol("ETH")
                .name("Ethereum Network")
                .decimals(18)
                .build();

        // AssetResponseMapper null slug, category, projectStatus fallbacks
        AssetResponseMapper mapper = new AssetResponseMapper();
        var mapped = mapper.mapToAssetResponse(asset, List.of(), List.of());
        assertEquals("ethereum-network", mapped.getSlug());
        assertEquals("Layer 1", mapped.getCategory());
        assertEquals("ACTIVE", mapped.getProjectStatus());

        // AssetConfigurationHelper.prepareContract (new contract + null decimals + null isVerified)
        AssetContractRepository contractRepo = (AssetContractRepository) Proxy.newProxyInstance(
                AssetContractRepository.class.getClassLoader(),
                new Class<?>[]{AssetContractRepository.class},
                (p, m, a) -> java.util.Optional.empty()
        );
        UpdateContractRequest contractReq = new UpdateContractRequest();
        contractReq.setNetworkId("ETHEREUM");
        contractReq.setContractAddress("0x1234567890abcdef1234567890abcdef12345678");
        contractReq.setTokenStandard("ERC20");
        contractReq.setDecimals(null);
        contractReq.setIsVerified(null);
        var contract = helper.prepareContract(asset, contractReq, contractRepo);
        assertEquals(18, contract.getDecimals());
        assertTrue(contract.getIsVerified());

        // AssetConfigurationHelper.applyMetadataUpdates (all non-null fields)
        UpdateMetadataRequest metaReq = new UpdateMetadataRequest();
        metaReq.setName("Ethereum");
        metaReq.setSlug("ethereum");
        metaReq.setCategory("Smart Contracts");
        metaReq.setDescription("Decentralized platform");
        metaReq.setIconUrl("https://cdn.oenexa.com/eth.png");
        metaReq.setWebsiteUrl("https://ethereum.org");
        metaReq.setWhitepaperUrl("https://ethereum.org/whitepaper");
        metaReq.setExplorerUrl("https://etherscan.io");
        metaReq.setProjectStatus("active");
        metaReq.setCoingeckoId("ethereum");
        metaReq.setCoinmarketcapId("1027");
        helper.applyMetadataUpdates(asset, metaReq);
        assertEquals("ACTIVE", asset.getProjectStatus());
        assertEquals("ethereum", asset.getCoingeckoId());
    }
}
