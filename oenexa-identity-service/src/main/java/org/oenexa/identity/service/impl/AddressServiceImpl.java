package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.identity.dto.AddressCreationRequest;
import org.oenexa.identity.dto.AddressDto;
import org.oenexa.identity.entity.AddressEntity;
import org.oenexa.identity.repository.AddressRepository;
import org.oenexa.identity.service.AddressService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

    private final AddressRepository addressRepository;

    @Override
    @Transactional
    public AddressDto createAddress(AddressCreationRequest request) {
        String addressId = "ADDR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        AddressEntity entity = new AddressEntity();
        entity.setAddressId(addressId);
        entity.setCustomerId(request.customerId());
        entity.setAddressLine1(request.addressLine1());
        entity.setAddressLine2(request.addressLine2());
        entity.setPostalCode(request.postalCode());
        entity.setCity(request.city());
        entity.setState(request.state());
        entity.setCountry(request.country().toUpperCase());

        // Validate address quality & status
        boolean validPostal = request.postalCode() != null && request.postalCode().trim().length() >= 3;
        if (validPostal) {
            entity.setVerificationStatus("VERIFIED");
            entity.setVerifiedAt(LocalDateTime.now());
        } else {
            entity.setVerificationStatus("PENDING");
        }

        AddressEntity saved = addressRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddressDto> getAddressesByCustomer(String customerId) {
        return addressRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    private AddressDto mapToDto(AddressEntity entity) {
        return new AddressDto(
                entity.getAddressId(),
                entity.getCustomerId(),
                entity.getAddressLine1(),
                entity.getAddressLine2(),
                entity.getPostalCode(),
                entity.getCity(),
                entity.getState(),
                entity.getCountry(),
                entity.getVerificationStatus(),
                entity.getVerifiedAt()
        );
    }
}
