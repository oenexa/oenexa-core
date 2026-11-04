package org.oenexa.kyc.service;

import org.oenexa.kyc.dto.request.SourceOfFundsRequest;
import org.oenexa.kyc.dto.request.SourceOfWealthRequest;
import org.oenexa.kyc.dto.response.SourceOfFundsDto;
import org.oenexa.kyc.dto.response.SourceOfWealthDto;
import org.oenexa.kyc.entity.SourceOfFundsEntity;
import org.oenexa.kyc.entity.SourceOfWealthEntity;
import org.oenexa.kyc.repository.SourceOfFundsRepository;
import org.oenexa.kyc.repository.SourceOfWealthRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SourceOfFundsWealthService {

    private final SourceOfFundsRepository fundsRepository;
    private final SourceOfWealthRepository wealthRepository;

    public SourceOfFundsWealthService(
            SourceOfFundsRepository fundsRepository,
            SourceOfWealthRepository wealthRepository
    ) {
        this.fundsRepository = fundsRepository;
        this.wealthRepository = wealthRepository;
    }

    @Transactional
    public SourceOfFundsDto addSourceOfFunds(UUID customerId, SourceOfFundsRequest request) {
        SourceOfFundsEntity entity = new SourceOfFundsEntity();
        entity.setCustomerId(customerId);
        entity.setSourceType(request.sourceType());
        entity.setAnnualIncome(request.annualIncome());
        entity.setCurrency(request.currency() != null ? request.currency() : "USD");
        entity.setEmployerName(request.employerName());
        entity.setOccupation(request.occupation());
        entity.setDocumentReference(request.documentReference());
        entity.setVerified(false);

        SourceOfFundsEntity saved = fundsRepository.save(entity);
        return mapToFundsDto(saved);
    }

    @Transactional
    public SourceOfWealthDto addSourceOfWealth(UUID customerId, SourceOfWealthRequest request) {
        SourceOfWealthEntity entity = new SourceOfWealthEntity();
        entity.setCustomerId(customerId);
        entity.setWealthType(request.wealthType());
        entity.setEstimatedNetWorth(request.estimatedNetWorth());
        entity.setCurrency(request.currency() != null ? request.currency() : "USD");
        entity.setWealthDescription(request.wealthDescription());
        entity.setVerified(false);

        SourceOfWealthEntity saved = wealthRepository.save(entity);
        return mapToWealthDto(saved);
    }

    @Transactional(readOnly = true)
    public List<SourceOfFundsDto> getSourceOfFunds(UUID customerId) {
        return fundsRepository.findByCustomerId(customerId).stream()
                .map(this::mapToFundsDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<SourceOfWealthDto> getSourceOfWealth(UUID customerId) {
        return wealthRepository.findByCustomerId(customerId).stream()
                .map(this::mapToWealthDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public SourceOfFundsDto verifySourceOfFunds(Long id, boolean verified) {
        SourceOfFundsEntity entity = fundsRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Source of funds not found: " + id));
        entity.setVerified(verified);
        return mapToFundsDto(fundsRepository.save(entity));
    }

    @Transactional
    public SourceOfWealthDto verifySourceOfWealth(Long id, boolean verified) {
        SourceOfWealthEntity entity = wealthRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Source of wealth not found: " + id));
        entity.setVerified(verified);
        return mapToWealthDto(wealthRepository.save(entity));
    }

    private SourceOfFundsDto mapToFundsDto(SourceOfFundsEntity entity) {
        return new SourceOfFundsDto(
                entity.getId(),
                entity.getSourceType(),
                entity.getAnnualIncome(),
                entity.getCurrency(),
                entity.getEmployerName(),
                entity.getOccupation(),
                entity.isVerified(),
                entity.getDocumentReference(),
                entity.getCreatedAt()
        );
    }

    private SourceOfWealthDto mapToWealthDto(SourceOfWealthEntity entity) {
        return new SourceOfWealthDto(
                entity.getId(),
                entity.getWealthType(),
                entity.getEstimatedNetWorth(),
                entity.getCurrency(),
                entity.getWealthDescription(),
                entity.isVerified(),
                entity.getCreatedAt()
        );
    }
}
