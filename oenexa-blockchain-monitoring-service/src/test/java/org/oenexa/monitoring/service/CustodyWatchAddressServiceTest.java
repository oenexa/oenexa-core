package org.oenexa.monitoring.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.MlKemCustodyKeyVault;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("INT-3: CustodyWatchAddressService Real Multi-Chain Watch-Only Deposit Provisioning")
class CustodyWatchAddressServiceTest {

    private static final byte[] TEST_SEED = HexFormat.of().parseHex(
            "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f");

    @Test
    @DisplayName("Given ONXC labeled as an EVM asset, When provisioning a watch address, Then custody cannot register it")
    void deniesMislabelledNativeAsset() {
        // Given
        List<MonitoredAddressEntity> store = new ArrayList<>();
        var service = new CustodyWatchAddressService(
                createInMemoryRepository(store, new AtomicLong(1)), true, "watch", 0);

        // When
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(101L, 1L, "ETHEREUM", " onxc ", 0));

        // Then
        assertTrue(store.isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(null, 1L, "ETHEREUM", "ETH", 0));
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(101L, 1L, " ", "ETH", 0));
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(101L, 1L, "ETHEREUM", " ", 0));
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(101L, 1L, "ETHEREUM", "ETH", -1));
        assertThrows(IllegalArgumentException.class,
                () -> service.provisionAndMonitorDepositAddress(101L, 1L, "DOGECOIN", "DOGE", 0));
    }

    @Test
    @DisplayName("Given an ML-KEM-768 sealed master seed, when provisioning ETH/BTC/TRX/SOL deposit addresses, then real cryptographic addresses are persisted idempotently")
    void givenSealedMasterSeed_whenProvisioningMultiChainDepositAddresses_thenPersistsRealAddressesIdempotently() {
        List<MonitoredAddressEntity> store = new ArrayList<>();
        AtomicLong idSeq = new AtomicLong(1);
        MonitoredAddressRepository fakeRepo = createInMemoryRepository(store, idSeq);

        MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
        vault.registerKey("monitoring-watch-key");
        SealedSeedEnvelope envelope = vault.sealMasterSeed("monitoring-watch-key", TEST_SEED);

        CustodyWatchAddressService service = new CustodyWatchAddressService(
                fakeRepo, vault, envelope, true, 0);

        MonitoredAddressEntity eth1 = service.provisionAndMonitorDepositAddress(101L, 1L, "ETHEREUM", "ETH", 0);
        MonitoredAddressEntity eth1Repeat = service.provisionAndMonitorDepositAddress(101L, 1L, "ETHEREUM", "ETH", 0);
        MonitoredAddressEntity btc = service.provisionAndMonitorDepositAddress(101L, 2L, "BITCOIN", "BTC", 0);
        MonitoredAddressEntity trx = service.provisionAndMonitorDepositAddress(101L, 3L, "TRON", "TRX", 0);
        MonitoredAddressEntity sol = service.provisionAndMonitorDepositAddress(101L, 4L, "SOLANA", "SOL", 0);

        assertEquals(eth1.getId(), eth1Repeat.getId(), "Same (chain, index) must be idempotent");
        assertTrue(eth1.getAddress().startsWith("0x") && eth1.getAddress().length() == 42);
        assertTrue(btc.getAddress().startsWith("tb1q"));
        assertTrue(trx.getAddress().startsWith("T") && trx.getAddress().length() == 34);
        assertTrue(sol.getAddress().length() >= 32 && sol.getAddress().length() <= 44);
        assertEquals(4, store.size());
    }

    private static MonitoredAddressRepository createInMemoryRepository(
            List<MonitoredAddressEntity> store,
            AtomicLong idSeq
    ) {
        return (MonitoredAddressRepository) Proxy.newProxyInstance(
                MonitoredAddressRepository.class.getClassLoader(),
                new Class<?>[]{MonitoredAddressRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByBlockchainIgnoreCaseAndAddressIgnoreCase" -> {
                        String chain = (String) args[0];
                        String addr = (String) args[1];
                        yield store.stream()
                                .filter(e -> e.getBlockchain().equalsIgnoreCase(chain)
                                        && e.getAddress().equalsIgnoreCase(addr))
                                .findFirst();
                    }
                    case "save" -> {
                        MonitoredAddressEntity entity = (MonitoredAddressEntity) args[0];
                        if (entity.getId() == null) {
                            entity.setId(idSeq.getAndIncrement());
                        }
                        store.add(entity);
                        yield entity;
                    }
                    case "findByUserId" -> {
                        Long uid = (Long) args[0];
                        yield store.stream().filter(e -> uid.equals(e.getUserId())).toList();
                    }
                    default -> Optional.empty();
                }
        );
    }
}
