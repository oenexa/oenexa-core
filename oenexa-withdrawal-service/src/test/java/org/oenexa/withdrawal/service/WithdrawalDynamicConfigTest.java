package org.oenexa.withdrawal.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.withdrawal.dto.RequestWithdrawalDto;
import org.oenexa.withdrawal.dto.WithdrawalResponseDto;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.oenexa.withdrawal.kafka.FakeWithdrawalEventPublisher;
import org.oenexa.withdrawal.repository.WithdrawalRepository;
import org.oenexa.withdrawal.repository.WithdrawalWhitelistRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("WithdrawalServiceImpl Dynamic Fee, Price & Confirmation BDD Test Suite")
class WithdrawalDynamicConfigTest {

    @Autowired
    private WithdrawalRepository withdrawalRepository;

    @Autowired
    private WithdrawalWhitelistRepository whitelistRepository;

    @Test
    @DisplayName("Given dynamically updated asset price, fee, and confirmations, When withdrawal requested, Then applies live dynamic values")
    void givenDynamicOverrides_whenWithdrawalRequested_thenAppliesDynamicValues() {
        // Given
        WithdrawalServiceImpl service = new WithdrawalServiceImpl(
                withdrawalRepository, whitelistRepository, new FakeWithdrawalEventPublisher()
        );
        service.updateAssetPrice("USDT", new BigDecimal("15.00"));
        service.updateAssetWithdrawalFee("USDT", new BigDecimal("0.25000000"));
        service.updateNetworkConfirmations("TRC20", 1);

        // When the configured price puts the request above the manual approval threshold
        WithdrawalResponseDto resp = service.requestWithdrawal(new RequestWithdrawalDto(
                "user-dyn-1", "USDT", "TRC20", "T" + "a".repeat(33),
                new BigDecimal("1000.00000000"), "123456"
        ));

        // Then
        assertEquals(0, new BigDecimal("0.25000000").compareTo(resp.fee()));
        assertEquals(0, new BigDecimal("999.75000000").compareTo(resp.netAmount()));
        assertEquals(1, resp.requiredConfirmations());
        assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, resp.status());

        // Invalid dynamic updates fail closed
        assertThrows(IllegalArgumentException.class, () -> service.updateAssetPrice("", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.updateAssetWithdrawalFee("BTC", new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> service.updateNetworkConfirmations("BTC", 0));
    }
}
