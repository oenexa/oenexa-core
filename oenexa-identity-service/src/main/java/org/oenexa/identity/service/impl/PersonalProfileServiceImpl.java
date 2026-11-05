package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.PersonalProfileDto;
import org.oenexa.identity.dto.PersonalProfileRequest;
import org.oenexa.identity.entity.PersonalProfileEntity;
import org.oenexa.identity.repository.PersonalProfileRepository;
import org.oenexa.identity.service.PersonalProfileService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PersonalProfileServiceImpl implements PersonalProfileService {

    private final PersonalProfileRepository personalProfileRepository;

    @Override
    @Transactional
    public PersonalProfileDto saveProfile(PersonalProfileRequest request) {
        PersonalProfileEntity entity = personalProfileRepository.findByCustomerId(request.customerId())
                .orElseGet(() -> {
                    PersonalProfileEntity newEntity = new PersonalProfileEntity();
                    newEntity.setCustomerId(request.customerId());
                    return newEntity;
                });

        entity.setFirstName(request.firstName());
        entity.setMiddleName(request.middleName());
        entity.setLastName(request.lastName());

        String legalName = request.fullLegalName();
        if (legalName == null || legalName.isBlank()) {
            legalName = request.firstName() + (request.middleName() != null ? " " + request.middleName() : "") + " " + request.lastName();
        }
        entity.setFullLegalName(legalName);

        entity.setDateOfBirth(request.dateOfBirth());
        entity.setGender(request.gender());
        entity.setNationality(request.nationality().toUpperCase());
        entity.setDualNationality(request.dualNationality() != null ? request.dualNationality().toUpperCase() : null);
        entity.setCountryOfBirth(request.countryOfBirth());
        entity.setCityOfBirth(request.cityOfBirth());
        entity.setMaritalStatus(request.maritalStatus());
        entity.setOccupation(request.occupation());
        entity.setEmploymentStatus(request.employmentStatus());
        entity.setTaxResidency(request.taxResidency());
        entity.setCountryOfResidence(request.countryOfResidence().toUpperCase());
        entity.setEmail(request.email());
        entity.setPhone(request.phone());

        PersonalProfileEntity saved = personalProfileRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalProfileDto getProfile(String customerId) {
        PersonalProfileEntity entity = personalProfileRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Personal profile not found for customer: " + customerId));
        return mapToDto(entity);
    }

    private PersonalProfileDto mapToDto(PersonalProfileEntity entity) {
        return new PersonalProfileDto(
                entity.getCustomerId(),
                entity.getFirstName(),
                entity.getMiddleName(),
                entity.getLastName(),
                entity.getFullLegalName(),
                entity.getDateOfBirth(),
                entity.getGender(),
                entity.getNationality(),
                entity.getDualNationality(),
                entity.getCountryOfBirth(),
                entity.getCityOfBirth(),
                entity.getMaritalStatus(),
                entity.getOccupation(),
                entity.getEmploymentStatus(),
                entity.getTaxResidency(),
                entity.getCountryOfResidence(),
                entity.getEmail(),
                entity.getPhone(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
