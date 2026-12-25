package org.oenexa.ledger.kafka.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.ledger.dto.LedgerCreditRequest;
import org.oenexa.ledger.dto.LedgerDebitRequest;
import org.oenexa.ledger.service.LedgerService;
import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class LedgerEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(LedgerEventConsumer.class);

    private final LedgerService ledgerService;
    private final ObjectReader eventReader;

    public LedgerEventConsumer(LedgerService ledgerService,
                               @Autowired(required = false) ObjectMapper objectMapper) {
        this.ledgerService = ledgerService;
        this.eventReader = (objectMapper != null ? objectMapper : new ObjectMapper()).reader()
                .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    @KafkaListener(topics = {EventTopics.WALLET_DEPOSIT_COMPLETED, "wallet.deposit.completed", EventTopics.DEPOSIT_CONFIRMED, "deposit.confirmed"},
                   groupId = "${oenexa.kafka.ledger.deposit-group:oenexa-ledger-deposit-group}")
    public void handleDepositCompleted(String message) {
        JsonNode payload = settlementPayload(message, "deposit");
        try {
            Long userId = payload.has("userId") ? payload.get("userId").asLong() : null;
            String currency = payload.has("currency") ? payload.get("currency").asText() : null;
            BigDecimal amount = payload.has("amount") ? new BigDecimal(payload.get("amount").asText()) : null;
            String txHash = payload.has("txHash") ? payload.get("txHash").asText() : null;

            if (userId != null && currency != null && amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
                ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                        .userId(userId)
                        .currency(currency)
                        .amount(amount)
                        .referenceId(txHash)
                        .referenceType("BLOCKCHAIN_DEPOSIT")
                        .description("On-chain deposit confirmed")
                        .build());
            }
        } catch (Exception e) {
            log.error("Failed to process deposit completed event for ledger: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = {EventTopics.WALLET_WITHDRAWAL_COMPLETED, "wallet.withdrawal.completed"},
                   groupId = "${oenexa.kafka.ledger.withdrawal-group:oenexa-ledger-withdrawal-group}")
    public void handleWithdrawalCompleted(String message) {
        JsonNode payload = settlementPayload(message, "withdrawal");
        try {
            Long userId = payload.has("userId") ? payload.get("userId").asLong() : null;
            String currency = payload.has("currency") ? payload.get("currency").asText() : null;
            BigDecimal amount = payload.has("amount") ? new BigDecimal(payload.get("amount").asText()) : null;
            String txHash = payload.has("txHash") ? payload.get("txHash").asText() : null;

            if (userId != null && currency != null && amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
                ledgerService.recordWithdrawalDebit(LedgerDebitRequest.builder()
                        .userId(userId)
                        .currency(currency)
                        .amount(amount)
                        .referenceId(txHash)
                        .referenceType("BLOCKCHAIN_WITHDRAWAL")
                        .description("On-chain withdrawal confirmed")
                        .build());
            }
        } catch (Exception e) {
            log.error("Failed to process withdrawal completed event for ledger: {}", e.getMessage(), e);
        }
    }

    // Let the listener container handle rejected messages. Never log the payment body.
    private JsonNode settlementPayload(String message, String type) {
        JsonNode root;
        try {
            root = eventReader.readTree(message);
        } catch (JsonProcessingException ex) {
            log.warn("event=LEDGER_EVENT_REJECTED type={} reason=malformed_json", type);
            throw new BusinessException("Invalid settlement event");
        }
        JsonNode payload = root.has("payload") ? root.get("payload") : root;
        if (isNative(payload) || (payload != root && isNative(root))) {
            log.warn("event=PQC_NATIVE_LEDGER_EVENT_REJECTED type={}", type);
            throw new BusinessException("Native ONXC settlement is unavailable");
        }
        return payload;
    }

    private static boolean isNative(JsonNode node) {
        return NativeSettlementPolicy.isHeld(node.path("currency").asText(), node.path("blockchain").asText())
                || NativeSettlementPolicy.isHeld(node.path("asset").asText(), node.path("network").asText());
    }
}
