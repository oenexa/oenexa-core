package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.TravelRuleStatus;

import java.math.BigDecimal;

@Entity
@Table(name = "travel_rule_transfers")
@Getter
@Setter
@NoArgsConstructor
public class TravelRuleTransferEntity extends AuditableEntity {

    @Column(name = "transfer_id", nullable = false, unique = true, length = 64)
    private String transferId;

    @Column(name = "transaction_hash", length = 128)
    private String transactionHash;

    @Column(name = "network", nullable = false, length = 30)
    private String network;

    @Column(name = "asset_symbol", nullable = false, length = 20)
    private String assetSymbol;

    @Column(name = "amount", nullable = false, precision = 24, scale = 8)
    private BigDecimal amount;

    @Column(name = "usd_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal usdValue;

    @Column(name = "originator_customer_id", nullable = false, length = 64)
    private String originatorCustomerId;

    @Column(name = "originator_legal_name", nullable = false, length = 200)
    private String originatorLegalName;

    @Column(name = "originator_account_or_wallet", nullable = false, length = 128)
    private String originatorAccountOrWallet;

    @Column(name = "originator_address", length = 256)
    private String originatorAddress;

    @Column(name = "originator_country", length = 10)
    private String originatorCountry;

    @Column(name = "originator_national_id", length = 64)
    private String originatorNationalId;

    @Column(name = "originator_id_type", length = 30)
    private String originatorIdType;

    @Column(name = "originator_vasp_id", nullable = false, length = 64)
    private String originatorVaspId;

    @Column(name = "beneficiary_legal_name", nullable = false, length = 200)
    private String beneficiaryLegalName;

    @Column(name = "beneficiary_account_or_wallet", nullable = false, length = 128)
    private String beneficiaryAccountOrWallet;

    @Column(name = "beneficiary_country", length = 10)
    private String beneficiaryCountry;

    @Column(name = "beneficiary_vasp_id", nullable = false, length = 64)
    private String beneficiaryVaspId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private TravelRuleStatus status = TravelRuleStatus.INITIATED;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "ivms101_payload", columnDefinition = "TEXT")
    private String ivms101Payload;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;

    // Explicit Getters and Setters
    public String getTransferId() { return transferId; }
    public void setTransferId(String transferId) { this.transferId = transferId; }

    public String getTransactionHash() { return transactionHash; }
    public void setTransactionHash(String transactionHash) { this.transactionHash = transactionHash; }

    public String getNetwork() { return network; }
    public void setNetwork(String network) { this.network = network; }

    public String getAssetSymbol() { return assetSymbol; }
    public void setAssetSymbol(String assetSymbol) { this.assetSymbol = assetSymbol; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getUsdValue() { return usdValue; }
    public void setUsdValue(BigDecimal usdValue) { this.usdValue = usdValue; }

    public String getOriginatorCustomerId() { return originatorCustomerId; }
    public void setOriginatorCustomerId(String originatorCustomerId) { this.originatorCustomerId = originatorCustomerId; }

    public String getOriginatorLegalName() { return originatorLegalName; }
    public void setOriginatorLegalName(String originatorLegalName) { this.originatorLegalName = originatorLegalName; }

    public String getOriginatorAccountOrWallet() { return originatorAccountOrWallet; }
    public void setOriginatorAccountOrWallet(String originatorAccountOrWallet) { this.originatorAccountOrWallet = originatorAccountOrWallet; }

    public String getOriginatorAddress() { return originatorAddress; }
    public void setOriginatorAddress(String originatorAddress) { this.originatorAddress = originatorAddress; }

    public String getOriginatorCountry() { return originatorCountry; }
    public void setOriginatorCountry(String originatorCountry) { this.originatorCountry = originatorCountry; }

    public String getOriginatorNationalId() { return originatorNationalId; }
    public void setOriginatorNationalId(String originatorNationalId) { this.originatorNationalId = originatorNationalId; }

    public String getOriginatorIdType() { return originatorIdType; }
    public void setOriginatorIdType(String originatorIdType) { this.originatorIdType = originatorIdType; }

    public String getOriginatorVaspId() { return originatorVaspId; }
    public void setOriginatorVaspId(String originatorVaspId) { this.originatorVaspId = originatorVaspId; }

    public String getBeneficiaryLegalName() { return beneficiaryLegalName; }
    public void setBeneficiaryLegalName(String beneficiaryLegalName) { this.beneficiaryLegalName = beneficiaryLegalName; }

    public String getBeneficiaryAccountOrWallet() { return beneficiaryAccountOrWallet; }
    public void setBeneficiaryAccountOrWallet(String beneficiaryAccountOrWallet) { this.beneficiaryAccountOrWallet = beneficiaryAccountOrWallet; }

    public String getBeneficiaryCountry() { return beneficiaryCountry; }
    public void setBeneficiaryCountry(String beneficiaryCountry) { this.beneficiaryCountry = beneficiaryCountry; }

    public String getBeneficiaryVaspId() { return beneficiaryVaspId; }
    public void setBeneficiaryVaspId(String beneficiaryVaspId) { this.beneficiaryVaspId = beneficiaryVaspId; }

    public TravelRuleStatus getStatus() { return status; }
    public void setStatus(TravelRuleStatus status) { this.status = status; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public String getIvms101Payload() { return ivms101Payload; }
    public void setIvms101Payload(String ivms101Payload) { this.ivms101Payload = ivms101Payload; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }
}
