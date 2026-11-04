package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.request.SourceOfFundsRequest;
import org.oenexa.kyc.dto.request.SourceOfWealthRequest;
import org.oenexa.kyc.dto.response.SourceOfFundsDto;
import org.oenexa.kyc.dto.response.SourceOfWealthDto;
import org.oenexa.kyc.repository.SourceOfFundsRepository;
import org.oenexa.kyc.repository.SourceOfWealthRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("SourceOfFundsWealthService Test Suite - Zero Mockito")
class SourceOfFundsWealthServiceTest {

    @Autowired
    private SourceOfFundsWealthService fundsWealthService;

    @Autowired
    private SourceOfFundsRepository fundsRepository;

    @Autowired
    private SourceOfWealthRepository wealthRepository;

    @BeforeEach
    void setUp() {
        fundsRepository.deleteAll();
        wealthRepository.deleteAll();
    }

    @Test
    @DisplayName("Given valid source of funds request, When addSourceOfFunds is called, Then entity is saved and mapped")
    void testAddAndGetSourceOfFunds() {
        UUID customerId = UUID.randomUUID();

        // With explicit currency
        SourceOfFundsRequest req1 = new SourceOfFundsRequest(
                SourceOfFundsType.EMPLOYMENT,
                new BigDecimal("120000.00"),
                "EUR",
                "Oenexa Inc",
                "Lead Architect",
                "DOC-SOF-001"
        );
        SourceOfFundsDto dto1 = fundsWealthService.addSourceOfFunds(customerId, req1);
        assertThat(dto1.id()).isNotNull();
        assertThat(dto1.currency()).isEqualTo("EUR");
        assertThat(dto1.verified()).isFalse();

        // With null currency (defaults to USD)
        SourceOfFundsRequest req2 = new SourceOfFundsRequest(
                SourceOfFundsType.INVESTMENTS,
                new BigDecimal("50000.00"),
                null,
                null,
                "Trader",
                null
        );
        SourceOfFundsDto dto2 = fundsWealthService.addSourceOfFunds(customerId, req2);
        assertThat(dto2.currency()).isEqualTo("USD");

        List<SourceOfFundsDto> list = fundsWealthService.getSourceOfFunds(customerId);
        assertThat(list).hasSize(2);

        // Verification
        SourceOfFundsDto verified = fundsWealthService.verifySourceOfFunds(dto1.id(), true);
        assertThat(verified.verified()).isTrue();

        assertThatThrownBy(() -> fundsWealthService.verifySourceOfFunds(999999L, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Given valid source of wealth request, When addSourceOfWealth is called, Then entity is saved and mapped")
    void testAddAndGetSourceOfWealth() {
        UUID customerId = UUID.randomUUID();

        // With explicit currency
        SourceOfWealthRequest req1 = new SourceOfWealthRequest(
                SourceOfWealthType.BUSINESS_OWNERSHIP,
                new BigDecimal("5000000.00"),
                "GBP",
                "Tech founder equity liquidation"
        );
        SourceOfWealthDto dto1 = fundsWealthService.addSourceOfWealth(customerId, req1);
        assertThat(dto1.id()).isNotNull();
        assertThat(dto1.currency()).isEqualTo("GBP");

        // With null currency (defaults to USD)
        SourceOfWealthRequest req2 = new SourceOfWealthRequest(
                SourceOfWealthType.SAVINGS_HISTORY,
                new BigDecimal("250000.00"),
                null,
                "Personal savings"
        );
        SourceOfWealthDto dto2 = fundsWealthService.addSourceOfWealth(customerId, req2);
        assertThat(dto2.currency()).isEqualTo("USD");

        List<SourceOfWealthDto> list = fundsWealthService.getSourceOfWealth(customerId);
        assertThat(list).hasSize(2);

        // Verification
        SourceOfWealthDto verified = fundsWealthService.verifySourceOfWealth(dto1.id(), true);
        assertThat(verified.verified()).isTrue();

        assertThatThrownBy(() -> fundsWealthService.verifySourceOfWealth(999999L, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
