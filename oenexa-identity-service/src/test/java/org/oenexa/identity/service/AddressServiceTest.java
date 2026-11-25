package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.identity.dto.AddressCreationRequest;
import org.oenexa.identity.dto.AddressDto;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeAddressRepository;
import org.oenexa.identity.service.impl.AddressServiceImpl;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AddressServiceTest {

    private FakeAddressRepository addressRepo;
    private AddressService addressService;

    @BeforeEach
    void setUp() {
        addressRepo = new FakeAddressRepository();
        addressService = new AddressServiceImpl(addressRepo);
    }

    @Test
    @DisplayName("Given valid address with valid postal code, When createAddress is called, Then address is VERIFIED")
    void testCreateAddress_Verified() {
        AddressCreationRequest request = new AddressCreationRequest(
                "cust-addr-1", "100 Pine Street", "Apt 2B", "94111", "San Francisco", "CA", "USA"
        );

        AddressDto dto = addressService.createAddress(request);

        assertThat(dto.addressId()).startsWith("ADDR-");
        assertThat(dto.verificationStatus()).isEqualTo("VERIFIED");
        assertThat(dto.verifiedAt()).isNotNull();

        List<AddressDto> list = addressService.getAddressesByCustomer("cust-addr-1");
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given address with short or null postal code, When createAddress is called, Then status is PENDING")
    void testCreateAddress_Pending() {
        AddressCreationRequest request1 = new AddressCreationRequest(
                "cust-addr-2", "No Postal Road", null, "1", "City", null, "USA"
        );
        AddressDto dto1 = addressService.createAddress(request1);
        assertThat(dto1.verificationStatus()).isEqualTo("PENDING");

        AddressCreationRequest request2 = new AddressCreationRequest(
                "cust-addr-3", "Null Postal Road", null, null, "City", null, "USA"
        );
        AddressDto dto2 = addressService.createAddress(request2);
        assertThat(dto2.verificationStatus()).isEqualTo("PENDING");
    }
}
