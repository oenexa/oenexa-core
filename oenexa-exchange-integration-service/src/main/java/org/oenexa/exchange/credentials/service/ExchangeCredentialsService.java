package org.oenexa.exchange.credentials.service;

import org.oenexa.common.util.AesEncryptionUtils;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.credentials.dto.ExchangeCredentialsResponse;
import org.oenexa.exchange.credentials.dto.RegisterExchangeCredentialsRequest;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsStatus;
import org.oenexa.exchange.credentials.repository.ExchangeCredentialsRepository;
import org.oenexa.exchange.messaging.kafka.ExchangeEventPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Vault-encrypted exchange API credentials registration, activation, masking, and lookup service.
 */
@Service
public class ExchangeCredentialsService {

    private final ExchangeConnectorRegistry connectorRegistry;
    private final ExchangeCredentialsRepository credentialsRepository;
    private final ExchangeEventPublisher eventPublisher;

    @Value("${oenexa.exchange.encryption-key:${EXCHANGE_ENCRYPTION_KEY:}}")
    private String encryptionKey;

    public ExchangeCredentialsService(
            ExchangeConnectorRegistry connectorRegistry,
            ExchangeCredentialsRepository credentialsRepository,
            ExchangeEventPublisher eventPublisher
    ) {
        this.connectorRegistry = connectorRegistry;
        this.credentialsRepository = credentialsRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ExchangeCredentialsResponse registerCredentials(RegisterExchangeCredentialsRequest request) {
        String key = requireEncryptionKey();
        ExchangeCredentialsEntity entity = new ExchangeCredentialsEntity();
        entity.setExchangeId(request.exchangeId());
        entity.setAccountLabel(request.accountLabel());
        entity.setApiKeyEncrypted(request.apiKey() != null ? AesEncryptionUtils.encrypt(request.apiKey(), key) : null);
        entity.setApiSecretEncrypted(request.apiSecret() != null ? AesEncryptionUtils.encrypt(request.apiSecret(), key) : null);
        entity.setPassphraseEncrypted(request.passphrase() != null ? AesEncryptionUtils.encrypt(request.passphrase(), key) : null);
        entity.setIsTestnet(request.isTestnet() != null && request.isTestnet());
        entity.setStatus(ExchangeCredentialsStatus.ACTIVE);
        entity.setTradingEnabled(true);

        ExchangeCredentialsEntity saved = credentialsRepository.save(entity);
        eventPublisher.publishExchangeConnected(saved.getExchangeId(), saved.getAccountLabel());

        return mapToCredentialsResponse(saved);
    }

    @Transactional
    public ExchangeCredentialsResponse validateAndActivate(String credentialsId) {
        ExchangeCredentialsEntity entity = credentialsRepository.findById(credentialsId)
                .orElseThrow(() -> new IllegalArgumentException("Credentials not found: " + credentialsId));

        ExchangeConnector connector = connectorRegistry.getConnector(entity.getExchangeId());
        boolean isValid = connector.validateCredentials(entity);

        if (isValid) {
            entity.setStatus(ExchangeCredentialsStatus.ACTIVE);
            entity.setTradingEnabled(true);
        } else {
            entity.setStatus(ExchangeCredentialsStatus.INVALID_CREDENTIALS);
            entity.setTradingEnabled(false);
        }

        ExchangeCredentialsEntity saved = credentialsRepository.save(entity);
        return mapToCredentialsResponse(saved);
    }

    public List<ExchangeCredentialsResponse> getCredentials(ExchangeId exchangeId) {
        List<ExchangeCredentialsEntity> list = exchangeId != null
                ? credentialsRepository.findByExchangeId(exchangeId)
                : credentialsRepository.findAll();

        return list.stream()
                .map(this::mapToCredentialsResponse)
                .collect(Collectors.toList());
    }

    public ExchangeCredentialsEntity findActiveCredentials(ExchangeId exchangeId) {
        return credentialsRepository
                .findByExchangeIdAndStatus(exchangeId, ExchangeCredentialsStatus.ACTIVE)
                .orElse(null);
    }

    private String requireEncryptionKey() {
        if (encryptionKey == null || encryptionKey.isBlank()) {
            throw new IllegalStateException("Exchange encryption key (oenexa.exchange.encryption-key / EXCHANGE_ENCRYPTION_KEY) must be configured");
        }
        return encryptionKey;
    }

    private ExchangeCredentialsResponse mapToCredentialsResponse(ExchangeCredentialsEntity entity) {
        String key = entity.getApiKeyEncrypted();
        String plainKey = key;
        if (key != null && key.startsWith("v1:")) {
            try {
                plainKey = AesEncryptionUtils.decrypt(key, requireEncryptionKey());
            } catch (Exception ex) {
                plainKey = key;
            }
        }
        String masked = (plainKey != null && plainKey.length() > 8)
                ? plainKey.substring(0, 4) + "..." + plainKey.substring(plainKey.length() - 4)
                : "****";

        return new ExchangeCredentialsResponse(
                entity.getId(),
                entity.getExchangeId(),
                entity.getAccountLabel(),
                masked,
                entity.getIsTestnet(),
                entity.getStatus(),
                entity.getTradingEnabled(),
                entity.getCreatedAt()
        );
    }
}
