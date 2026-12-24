package org.oenexa.ledger.kafka.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.ledger.dto.LedgerCreditRequest;
import org.oenexa.ledger.dto.LedgerDebitRequest;
import org.oenexa.ledger.dto.LedgerTransferRequest;
import org.oenexa.ledger.service.LedgerService;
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
    private final ObjectMapper objectMapper;

    public LedgerEventConsumer(LedgerService ledgerService,
                               @Autowired(required = false) ObjectMapper objectMapper) {
        this.ledgerService = ledgerService;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    @KafkaListener(topics = {EventTopics.WALLET_DEPOSIT_COMPLETED, "wallet.deposit.completed", EventTopics.DEPOSIT_CONFIRMED, "deposit.confirmed"},
                   groupId = "${oenexa.kafka.ledger.deposit-group:oenexa-ledger-deposit-group}")
    public void handleDepositCompleted(String message) {
        log.info("Received deposit completed event for ledger accounting: {}", message);
        try {
            JsonNode root = objectMapper.readTree(message);
            JsonNode payload = root.has("payload") ? root.get("payload") : root;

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
        log.info("Received withdrawal completed event for ledger accounting: {}", message);
        try {
            JsonNode root = objectMapper.readTree(message);
            JsonNode payload = root.has("payload") ? root.get("payload") : root;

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
}
