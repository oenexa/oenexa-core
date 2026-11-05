package org.oenexa.identity.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.service.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityControllersTest {

    private IdentityController identityController;
    private DocumentController documentController;
    private BiometricController biometricController;
    private AddressController addressController;

    private StubIdentityManagementService stubIdentityService;
    private StubPersonalProfileService stubProfileService;
    private StubAddressService stubAddressService;
    private StubIdentityDocumentService stubDocService;
    private StubBiometricVerificationService stubBioService;

    @BeforeEach
    void setUp() {
        stubIdentityService = new StubIdentityManagementService();
        stubProfileService = new StubPersonalProfileService();
        stubAddressService = new StubAddressService();
        stubDocService = new StubIdentityDocumentService();
        stubBioService = new StubBiometricVerificationService();

        identityController = new IdentityController(stubIdentityService, stubProfileService);
        documentController = new DocumentController(stubDocService);
        biometricController = new BiometricController(stubBioService);
        addressController = new AddressController(stubAddressService);
    }

    @Test
    @DisplayName("Given valid identity request, When identityController.createIdentity is called, Then 201 CREATED is returned")
    void testIdentityController_CreateAndGet() {
        IdentityCreationRequest req = new IdentityCreationRequest("c-1", "ID-100", IdentityType.PASSPORT, "USA");
        var res = identityController.createIdentity(req);
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        assertThat(res.getBody().getData().customerId()).isEqualTo("c-1");

        var getRes = identityController.getIdentity("ID-100");
        assertThat(getRes.getStatusCode().value()).isEqualTo(200);

        var updRes = identityController.updateIdentity("ID-100", new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED));
        assertThat(updRes.getStatusCode().value()).isEqualTo(200);

        var delRes = identityController.deleteIdentity("ID-100");
        assertThat(delRes.getStatusCode().value()).isEqualTo(200);

        var sumRes = identityController.getCustomerSummary("c-1");
        assertThat(sumRes.getStatusCode().value()).isEqualTo(200);

        PersonalProfileRequest profReq = new PersonalProfileRequest("c-1", "A", null, "B", "A B", LocalDate.now(), "M", "USA", null, null, null, null, null, null, null, "USA", "a@b.com", "123");
        var profRes = identityController.saveProfile(profReq);
        assertThat(profRes.getStatusCode().value()).isEqualTo(201);
    }

    @Test
    @DisplayName("Given valid document request, When documentController is called, Then success responses returned")
    void testDocumentController() {
        DocumentUploadDtoRequest req = new DocumentUploadDtoRequest("ID-1", "c-1", IdentityType.PASSPORT, "DOC-1", "USA", LocalDate.now(), LocalDate.now().plusYears(5), null, null);
        var uploadRes = documentController.uploadDocument(req);
        assertThat(uploadRes.getStatusCode().value()).isEqualTo(201);

        var verifyRes = documentController.verifyDocument(new DocumentVerificationDtoRequest("DOC-1", null, null, null, null));
        assertThat(verifyRes.getStatusCode().value()).isEqualTo(200);

        var listRes = documentController.getDocumentsByCustomer("c-1");
        assertThat(listRes.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given biometric request, When biometricController is called, Then success responses returned")
    void testBiometricController() {
        var verifyRes = biometricController.verifyBiometrics(new BiometricVerificationDtoRequest("c-1", "selfie", null, null, null));
        assertThat(verifyRes.getStatusCode().value()).isEqualTo(200);

        var listRes = biometricController.getVerificationsByCustomer("c-1");
        assertThat(listRes.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given address request, When addressController is called, Then success responses returned")
    void testAddressController() {
        var createRes = addressController.createAddress(new AddressCreationRequest("c-1", "123 Main", null, "10001", "NYC", "NY", "USA"));
        assertThat(createRes.getStatusCode().value()).isEqualTo(201);

        var listRes = addressController.getAddressesByCustomer("c-1");
        assertThat(listRes.getStatusCode().value()).isEqualTo(200);
    }

    // Zero-Mock Stubs
    static class StubIdentityManagementService implements IdentityManagementService {
        @Override public IdentityDto createIdentity(IdentityCreationRequest request) {
            return new IdentityDto("ID-STUB", request.customerId(), request.identityNumber(), request.identityType(), IdentityStatus.PENDING, request.countryCode(), 90, 50, 1, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public IdentityDto getIdentity(String identityId) {
            return new IdentityDto(identityId, "c-1", "NUM", IdentityType.PASSPORT, IdentityStatus.PENDING, "USA", 90, 50, 1, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public IdentityDto updateIdentity(String identityId, IdentityUpdateRequest request) {
            return new IdentityDto(identityId, "c-1", "NUM", IdentityType.PASSPORT, IdentityStatus.VERIFIED, "USA", 90, 50, 2, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public void deleteIdentity(String identityId) {}
        @Override public List<IdentityDto> getIdentitiesByCustomer(String customerId) { return List.of(); }
        @Override public CustomerSummaryDto getCustomerSummary(String customerId) {
            return new CustomerSummaryDto(customerId, null, List.of(), List.of(), List.of(), List.of(), 90, "VERIFIED");
        }
    }

    static class StubPersonalProfileService implements PersonalProfileService {
        @Override public PersonalProfileDto saveProfile(PersonalProfileRequest request) {
            return new PersonalProfileDto(request.customerId(), request.firstName(), request.middleName(), request.lastName(), request.fullLegalName(), request.dateOfBirth(), request.gender(), request.nationality(), request.dualNationality(), request.countryOfBirth(), request.cityOfBirth(), request.maritalStatus(), request.occupation(), request.employmentStatus(), request.taxResidency(), request.countryOfResidence(), request.email(), request.phone(), LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public PersonalProfileDto getProfile(String customerId) { return null; }
    }

    static class StubAddressService implements AddressService {
        @Override public AddressDto createAddress(AddressCreationRequest request) {
            return new AddressDto("ADDR-1", request.customerId(), request.addressLine1(), request.addressLine2(), request.postalCode(), request.city(), request.state(), request.country(), "VERIFIED", LocalDateTime.now());
        }
        @Override public List<AddressDto> getAddressesByCustomer(String customerId) { return List.of(); }
    }

    static class StubIdentityDocumentService implements IdentityDocumentService {
        @Override public IdentityDocumentDto uploadDocument(DocumentUploadDtoRequest request) {
            return new IdentityDocumentDto("DOC-1", request.identityId(), request.customerId(), request.documentType(), request.documentNumber(), request.issuingCountry(), request.issueDate(), request.expirationDate(), "VERIFIED", null, null, null, null, null, null, null, null, null, 95, true, false, false, 95, LocalDateTime.now());
        }
        @Override public IdentityDocumentDto verifyDocument(DocumentVerificationDtoRequest request) {
            return new IdentityDocumentDto(request.documentId(), null, "c-1", IdentityType.PASSPORT, "NUM", "USA", null, LocalDate.now(), "VERIFIED", null, null, null, null, null, null, null, null, null, 95, true, false, false, 95, LocalDateTime.now());
        }
        @Override public List<IdentityDocumentDto> getDocumentsByCustomer(String customerId) { return List.of(); }
    }

    static class StubBiometricVerificationService implements BiometricVerificationService {
        @Override public BiometricVerificationDto verifyBiometrics(BiometricVerificationDtoRequest request) {
            return new BiometricVerificationDto("BIO-1", request.customerId(), true, true, true, 95, false, true, 92, true, 93, "VERIFIED", LocalDateTime.now());
        }
        @Override public List<BiometricVerificationDto> getVerificationsByCustomer(String customerId) { return List.of(); }
    }
}
