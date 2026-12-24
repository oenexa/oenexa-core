package org.oenexa.compliance.service.impl;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.entity.CounterpartyVaspEntity;
import org.oenexa.compliance.entity.TravelRuleTransferEntity;
import org.oenexa.compliance.kafka.BlockchainComplianceEventPublisher;
import org.oenexa.compliance.repository.CounterpartyVaspRepository;
import org.oenexa.compliance.repository.TravelRuleTransferRepository;
import org.oenexa.compliance.service.TravelRuleEngine;
import org.oenexa.compliance.service.TravelRuleService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TravelRuleServiceImpl implements TravelRuleService {

    private final TravelRuleTransferRepository travelRuleTransferRepository;
    private final CounterpartyVaspRepository counterpartyVaspRepository;
    private final TravelRuleEngine travelRuleEngine;
    private final BlockchainComplianceEventPublisher eventPublisher;

    @Value("${oenexa.compliance.vasp.oenexa-url:https://api.oenexa.com/travelrule}")
    private String oenexaVaspUrl = "https://api.oenexa.com/travelrule";

    @Value("${oenexa.compliance.vasp.coinbase-url:https://api.coinbase.com/travelrule}")
    private String coinbaseVaspUrl = "https://api.coinbase.com/travelrule";

    @Value("${oenexa.compliance.vasp.binance-url:https://api.binance.com/travelrule}")
    private String binanceVaspUrl = "https://api.binance.com/travelrule";

    @Value("${oenexa.compliance.vasp.kraken-url:https://api.kraken.com/travelrule}")
    private String krakenVaspUrl = "https://api.kraken.com/travelrule";

    @Value("${oenexa.compliance.vasp.garantex-url:https://api.garantex.ru/travelrule}")
    private String garantexVaspUrl = "https://api.garantex.ru/travelrule";

    @PostConstruct
    public void initVaspDirectory() {
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-OENEXA", "OENEXA", "Oenexa Digital Bank AG", "549300OENEXADIGITAL01", "CH",
                VaspLicensingStatus.LICENSED, 100, TravelRuleProtocol.OENEXA_DIRECT, false, oenexaVaspUrl
        ));
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-COINBASE", "Coinbase", "Coinbase Inc", "549300COINBASE99887766", "US",
                VaspLicensingStatus.LICENSED, 95, TravelRuleProtocol.TRISA, false, coinbaseVaspUrl
        ));
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-BINANCE", "Binance", "Binance Global FZE", "549300BINANCEGLOBAL01", "AE",
                VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.NOTABENE, false, binanceVaspUrl
        ));
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-KRAKEN", "Kraken", "Payward Inc", "549300PAYWARDKRAKEN01", "US",
                VaspLicensingStatus.LICENSED, 95, TravelRuleProtocol.TRISA, false, krakenVaspUrl
        ));
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-GARANTEX", "Garantex", "Garantex Europe s.r.o.", "SANCTIONED-GARANTEX-01", "RU",
                VaspLicensingStatus.SANCTIONED, 10, TravelRuleProtocol.TRISA, true, garantexVaspUrl
        ));
        seedVaspIfNotExists(new CounterpartyVaspDto(
                "VASP-CHILIPOKER", "ChiliPoker", "Chili Casino Unlicensed VASP", null, "KP",
                VaspLicensingStatus.SANCTIONED, 0, TravelRuleProtocol.OPEN_VASPA, true, null
        ));
    }

    private void seedVaspIfNotExists(CounterpartyVaspDto dto) {
        if (counterpartyVaspRepository.findByVaspId(dto.vaspId()).isEmpty()) {
            registerVasp(dto);
        }
    }

    @Override
    @Transactional
    public TravelRuleTransferDto initiateTravelRule(TravelRuleInitiateRequest request) {
        CounterpartyVaspDto origVasp = getVasp(request.originatorVaspId());
        CounterpartyVaspDto beneVasp = counterpartyVaspRepository.findByVaspId(request.beneficiaryVaspId())
                .map(this::mapVaspToDto)
                .orElse(null);

        TravelRuleEngine.TravelRuleDecision decision = travelRuleEngine.evaluateTransfer(request, origVasp, beneVasp);

        TravelRuleTransferEntity entity = new TravelRuleTransferEntity();
        entity.setTransferId("TR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setTransactionHash(request.transactionHash());
        entity.setNetwork(request.network());
        entity.setAssetSymbol(request.assetSymbol());
        entity.setAmount(request.amount());
        entity.setUsdValue(request.usdValue());
        entity.setOriginatorCustomerId(request.originatorCustomerId());
        entity.setOriginatorLegalName(request.originatorLegalName());
        entity.setOriginatorAccountOrWallet(request.originatorAccountOrWallet());
        entity.setOriginatorAddress(request.originatorAddress());
        entity.setOriginatorCountry(request.originatorCountry());
        entity.setOriginatorNationalId(request.originatorNationalId());
        entity.setOriginatorIdType(request.originatorIdType());
        entity.setOriginatorVaspId(request.originatorVaspId());
        entity.setBeneficiaryLegalName(request.beneficiaryLegalName());
        entity.setBeneficiaryAccountOrWallet(request.beneficiaryAccountOrWallet());
        entity.setBeneficiaryCountry(request.beneficiaryCountry());
        entity.setBeneficiaryVaspId(request.beneficiaryVaspId());
        entity.setStatus(decision.status());
        entity.setRejectionReason(decision.rejectionReason());
        entity.setIvms101Payload(decision.ivms101Payload());
        entity.setAuditSignature(decision.auditSignature());

        TravelRuleTransferEntity saved = travelRuleTransferRepository.save(entity);

        // Publish event
        PlatformEvent event = PlatformEvent.create(
                "TRAVEL_RULE_INITIATED",
                saved.getOriginatorCustomerId(),
                "TRAVEL_RULE_TRANSFER",
                "Travel rule transfer " + saved.getTransferId() + " status: " + saved.getStatus(),
                Map.of(
                        "transferId", saved.getTransferId(),
                        "txHash", saved.getTransactionHash() != null ? saved.getTransactionHash() : "N/A",
                        "status", saved.getStatus().name(),
                        "amount", saved.getAmount(),
                        "usdValue", saved.getUsdValue()
                )
        );
        eventPublisher.publishTravelRuleInitiated(event);

        String origName = origVasp.name();
        String beneName = beneVasp != null ? beneVasp.name() : "UNKNOWN";
        return mapTransferToDto(saved, origName, beneName);
    }

    @Override
    @Transactional
    public TravelRuleTransferDto verifyTravelRule(TravelRuleVerificationRequest request) {
        TravelRuleTransferEntity entity = travelRuleTransferRepository.findByTransferId(request.transferId())
                .orElseThrow(() -> new IllegalArgumentException("Travel rule transfer not found: " + request.transferId()));

        if ("APPROVE".equalsIgnoreCase(request.decision())) {
            entity.setStatus(TravelRuleStatus.COMPLETED);
        } else {
            entity.setStatus(TravelRuleStatus.REJECTED);
            entity.setRejectionReason(request.verifierNotes() != null ? request.verifierNotes() : "Rejected by compliance officer");
        }

        TravelRuleTransferEntity updated = travelRuleTransferRepository.save(entity);

        PlatformEvent event = PlatformEvent.create(
                "TRAVEL_RULE_COMPLETED",
                updated.getOriginatorCustomerId(),
                "TRAVEL_RULE_DECISION",
                "Travel rule transfer " + updated.getTransferId() + " resolved to " + updated.getStatus(),
                Map.of(
                        "transferId", updated.getTransferId(),
                        "status", updated.getStatus().name()
                )
        );
        eventPublisher.publishTravelRuleCompleted(event);

        CounterpartyVaspDto orig = getVasp(updated.getOriginatorVaspId());
        CounterpartyVaspDto bene = getVasp(updated.getBeneficiaryVaspId());

        return mapTransferToDto(updated, orig.name(), bene.name());
    }

    @Override
    @Transactional(readOnly = true)
    public TravelRuleTransferDto getTransfer(String transferId) {
        TravelRuleTransferEntity entity = travelRuleTransferRepository.findByTransferId(transferId)
                .orElseThrow(() -> new IllegalArgumentException("Travel rule transfer not found: " + transferId));
        CounterpartyVaspDto orig = getVasp(entity.getOriginatorVaspId());
        CounterpartyVaspDto bene = getVasp(entity.getBeneficiaryVaspId());
        return mapTransferToDto(entity, orig.name(), bene.name());
    }

    @Override
    @Transactional(readOnly = true)
    public CounterpartyVaspDto getVasp(String vaspId) {
        return counterpartyVaspRepository.findByVaspId(vaspId)
                .map(this::mapVaspToDto)
                .orElse(new CounterpartyVaspDto(
                        vaspId, "Unknown VASP", "Unknown VASP Entity", null, "XX",
                        VaspLicensingStatus.UNLICENSED, 0, TravelRuleProtocol.TRISA, false, null
                ));
    }

    @Override
    @Transactional
    public CounterpartyVaspDto registerVasp(CounterpartyVaspDto dto) {
        CounterpartyVaspEntity entity = counterpartyVaspRepository.findByVaspId(dto.vaspId())
                .orElseGet(CounterpartyVaspEntity::new);

        entity.setVaspId(dto.vaspId());
        entity.setName(dto.name());
        entity.setLegalName(dto.legalName());
        entity.setLei(dto.lei());
        entity.setJurisdictionCountry(dto.jurisdictionCountry());
        entity.setLicensingStatus(dto.licensingStatus() != null ? dto.licensingStatus() : VaspLicensingStatus.LICENSED);
        entity.setComplianceScore(dto.complianceScore());
        entity.setTravelRuleProtocol(dto.travelRuleProtocol() != null ? dto.travelRuleProtocol() : TravelRuleProtocol.TRISA);
        entity.setSanctioned(dto.isSanctioned());
        entity.setApiEndpoint(dto.apiEndpoint());

        CounterpartyVaspEntity saved = counterpartyVaspRepository.save(entity);
        return mapVaspToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CounterpartyVaspDto> listVasps() {
        return counterpartyVaspRepository.findAll()
                .stream()
                .map(this::mapVaspToDto)
                .toList();
    }

    private CounterpartyVaspDto mapVaspToDto(CounterpartyVaspEntity entity) {
        return new CounterpartyVaspDto(
                entity.getVaspId(),
                entity.getName(),
                entity.getLegalName(),
                entity.getLei(),
                entity.getJurisdictionCountry(),
                entity.getLicensingStatus(),
                entity.getComplianceScore(),
                entity.getTravelRuleProtocol(),
                entity.isSanctioned(),
                entity.getApiEndpoint()
        );
    }

    private TravelRuleTransferDto mapTransferToDto(TravelRuleTransferEntity entity, String origVaspName, String beneVaspName) {
        return new TravelRuleTransferDto(
                entity.getTransferId(),
                entity.getTransactionHash(),
                entity.getNetwork(),
                entity.getAssetSymbol(),
                entity.getAmount(),
                entity.getUsdValue(),
                entity.getOriginatorCustomerId(),
                entity.getOriginatorLegalName(),
                entity.getOriginatorAccountOrWallet(),
                entity.getOriginatorVaspId(),
                origVaspName,
                entity.getBeneficiaryLegalName(),
                entity.getBeneficiaryAccountOrWallet(),
                entity.getBeneficiaryVaspId(),
                beneVaspName,
                entity.getStatus(),
                entity.getRejectionReason(),
                entity.getIvms101Payload(),
                entity.getAuditSignature(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
