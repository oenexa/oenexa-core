package org.oenexa.identity.service;

import org.oenexa.identity.dto.AddressCreationRequest;
import org.oenexa.identity.dto.AddressDto;

import java.util.List;

public interface AddressService {
    AddressDto createAddress(AddressCreationRequest request);
    List<AddressDto> getAddressesByCustomer(String customerId);
}
