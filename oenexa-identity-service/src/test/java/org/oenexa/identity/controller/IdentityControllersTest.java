package org.oenexa.identity.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.service.*;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Identity Controllers BDD Test Suite")
class IdentityControllersTest {

    private IdentityController identityController;
    private DocumentController documentController;
    private BiometricController biometricController;
    private AddressController addressController;
    private JwksController jwksController;

    @BeforeEach
    void setUp() {
        identityController = new IdentityController(new InMemoryIdentityManagementService(), new InMemoryPersonalProfileService());
        documentController = new DocumentController(new InMemoryIdentityDocumentService());
        biometricController = new BiometricController(new InMemoryBiometricVerificationService());
        addressController = new AddressController(new InMemoryAddressService());

        JwtProperties props = new JwtProperties();
        props.setIssuer("https://id.oenexa.com");
        props.setAsymmetricEnabled(true);
        jwksController = new JwksController(new JwtTokenProvider(props), props);
    }

    @Test
    @DisplayName("Given valid identity requests, When IdentityController endpoints execute, Then return expected status codes")
    void testIdentityController_CreateAndGet() {
        var res = identityController.createIdentity(new IdentityCreationRequest("c-1", "ID-100", IdentityType.PASSPORT, "USA"));
        assertThat(res.getStatusCode().value()).isEqualTo(201);
        assertThat(res.getBody().getData().customerId()).isEqualTo("c-1");

        assertThat(identityController.getIdentity("ID-100").getStatusCode().value()).isEqualTo(200);
        assertThat(identityController.updateIdentity("ID-100",
                new IdentityUpdateRequest(null, null, null, IdentityStatus.VERIFIED)).getStatusCode().value()).isEqualTo(200);
        assertThat(identityController.deleteIdentity("ID-100").getStatusCode().value()).isEqualTo(200);
        assertThat(identityController.getCustomerSummary("c-1").getStatusCode().value()).isEqualTo(200);
        assertThat(identityController.saveProfile(new PersonalProfileRequest(
                "c-1", "A", null, "B", "A B", LocalDate.now(), "M", "USA",
                null, null, null, null, null, null, null, "USA", "a@b.com", "123")).getStatusCode().value()).isEqualTo(201);
    }

    @Test
    @DisplayName("Given valid document requests, When DocumentController endpoints execute, Then return success responses")
    void testDocumentController() {
        var uploadRes = documentController.uploadDocument(new DocumentUploadDtoRequest(
                "ID-1", "c-1", IdentityType.PASSPORT, "DOC-1", "USA", LocalDate.now(), LocalDate.now().plusYears(5), null, null));
        assertThat(uploadRes.getStatusCode().value()).isEqualTo(201);
        assertThat(documentController.verifyDocument(new DocumentVerificationDtoRequest("DOC-1", null, null, null, null))
                .getStatusCode().value()).isEqualTo(200);
        assertThat(documentController.getDocumentsByCustomer("c-1").getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given biometric and address requests, When controllers execute, Then return success responses")
    void testBiometricAndAddressControllers() {
        assertThat(biometricController.verifyBiometrics(
                new BiometricVerificationDtoRequest("c-1", "selfie", null, null, null)).getStatusCode().value()).isEqualTo(200);
        assertThat(biometricController.getVerificationsByCustomer("c-1").getStatusCode().value()).isEqualTo(200);
        assertThat(addressController.createAddress(
                new AddressCreationRequest("c-1", "123 Main", null, "10001", "NYC", "NY", "USA")).getStatusCode().value()).isEqualTo(201);
        assertThat(addressController.getAddressesByCustomer("c-1").getStatusCode().value()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given OIDC JWKS controller, When jwks and openidConfiguration are called, Then return JWK keys and issuer metadata")
    void testJwksAndOpenidConfiguration() {
        var jwksResp = jwksController.jwks();
        var oidcResp = jwksController.openidConfiguration();

        assertThat(jwksResp.getStatusCode().value()).isEqualTo(200);
        assertThat(jwksResp.getBody()).containsKey("keys");
        assertThat(oidcResp.getStatusCode().value()).isEqualTo(200);
        assertThat(oidcResp.getBody()).containsEntry("issuer", "https://id.oenexa.com");

        // Fallback issuer & non-HTTP issuer branches
        JwtProperties blankIssuerProps = new JwtProperties();
        blankIssuerProps.setIssuer("  ");
        var blankOidc = new JwksController(new JwtTokenProvider(blankIssuerProps), blankIssuerProps).openidConfiguration();
        assertThat(blankOidc.getBody()).containsEntry("issuer", "https://id.oenexa.com");

        JwtProperties customIssuerProps = new JwtProperties();
        customIssuerProps.setIssuer("oenexa");
        var customOidc = new JwksController(new JwtTokenProvider(customIssuerProps), customIssuerProps).openidConfiguration();
        assertThat(customOidc.getBody()).containsEntry("issuer", "oenexa");
        assertThat(customOidc.getBody().get("jwks_uri").toString()).startsWith("https://id.oenexa.com");
    }

    static class InMemoryIdentityManagementService implements IdentityManagementService {
        @Override public IdentityDto createIdentity(IdentityCreationRequest request) {
            return new IdentityDto("ID-MEM", request.customerId(), request.identityNumber(), request.identityType(),
                    IdentityStatus.PENDING, request.countryCode(), 90, 50, 1, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public IdentityDto getIdentity(String identityId) {
            return new IdentityDto(identityId, "c-1", "NUM", IdentityType.PASSPORT, IdentityStatus.PENDING,
                    "USA", 90, 50, 1, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public IdentityDto updateIdentity(String identityId, IdentityUpdateRequest request) {
            return new IdentityDto(identityId, "c-1", "NUM", IdentityType.PASSPORT, IdentityStatus.VERIFIED,
                    "USA", 90, 50, 2, LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public void deleteIdentity(String identityId) {}
        @Override public List<IdentityDto> getIdentitiesByCustomer(String customerId) { return List.of(); }
        @Override public CustomerSummaryDto getCustomerSummary(String customerId) {
            return new CustomerSummaryDto(customerId, null, List.of(), List.of(), List.of(), List.of(), 90, "VERIFIED");
        }
    }

    static class InMemoryPersonalProfileService implements PersonalProfileService {
        @Override public PersonalProfileDto saveProfile(PersonalProfileRequest r) {
            return new PersonalProfileDto(r.customerId(), r.firstName(), r.middleName(), r.lastName(), r.fullLegalName(),
                    r.dateOfBirth(), r.gender(), r.nationality(), r.dualNationality(), r.countryOfBirth(), r.cityOfBirth(),
                    r.maritalStatus(), r.occupation(), r.employmentStatus(), r.taxResidency(), r.countryOfResidence(),
                    r.email(), r.phone(), LocalDateTime.now(), LocalDateTime.now());
        }
        @Override public PersonalProfileDto getProfile(String customerId) { return null; }
    }

    static class InMemoryAddressService implements AddressService {
        @Override public AddressDto createAddress(AddressCreationRequest r) {
            return new AddressDto("ADDR-1", r.customerId(), r.addressLine1(), r.addressLine2(),
                    r.postalCode(), r.city(), r.state(), r.country(), "VERIFIED", LocalDateTime.now());
        }
        @Override public List<AddressDto> getAddressesByCustomer(String customerId) { return List.of(); }
    }

    static class InMemoryIdentityDocumentService implements IdentityDocumentService {
        @Override public IdentityDocumentDto uploadDocument(DocumentUploadDtoRequest r) {
            return new IdentityDocumentDto("DOC-1", r.identityId(), r.customerId(), r.documentType(),
                    r.documentNumber(), r.issuingCountry(), r.issueDate(), r.expirationDate(), "VERIFIED",
                    null, null, null, null, null, null, null, null, null, 95, true, false, false, 95, LocalDateTime.now());
        }
        @Override public IdentityDocumentDto verifyDocument(DocumentVerificationDtoRequest r) {
            return new IdentityDocumentDto(r.documentId(), null, "c-1", IdentityType.PASSPORT, "NUM", "USA",
                    null, LocalDate.now(), "VERIFIED", null, null, null, null, null, null, null, null, null,
                    95, true, false, false, 95, LocalDateTime.now());
        }
        @Override public List<IdentityDocumentDto> getDocumentsByCustomer(String customerId) { return List.of(); }
    }

    static class InMemoryBiometricVerificationService implements BiometricVerificationService {
        @Override public BiometricVerificationDto verifyBiometrics(BiometricVerificationDtoRequest r) {
            return new BiometricVerificationDto("BIO-1", r.customerId(), true, true, true, 95, false, true,
                    92, true, 93, "VERIFIED", LocalDateTime.now());
        }
        @Override public List<BiometricVerificationDto> getVerificationsByCustomer(String customerId) { return List.of(); }
    }
}
