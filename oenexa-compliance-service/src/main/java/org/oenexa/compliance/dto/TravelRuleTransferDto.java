package org.oenexa.compliance.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TravelRuleTransferDto(
        String transferId,
        String transactionHash,
        String network,
        String assetSymbol,
        BigDecimal amount,
        BigDecimal usdValue,
        String originatorCustomerId,
        String originatorLegalName,
        String originatorAccountOrWallet,
        String originatorVaspId,
        String originatorVaspName,
        String beneficiaryLegalName,
        String beneficiaryAccountOrWallet,
        String beneficiaryVaspId,
        String beneficiaryVaspName,
        TravelRuleStatus status,
        String rejectionReason,
        String ivms101Payload,
        String auditSignature,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
