package org.oenexa.identity.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.service.IdentityManagementService;
import org.oenexa.identity.service.PersonalProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class IdentityController {

    private final IdentityManagementService identityManagementService;
    private final PersonalProfileService personalProfileService;

    @PostMapping("/identities")
    public ResponseEntity<ApiResponse<IdentityDto>> createIdentity(@Valid @RequestBody IdentityCreationRequest request) {
        IdentityDto dto = identityManagementService.createIdentity(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Identity record created successfully", dto));
    }

    @GetMapping("/identities/{id}")
    public ResponseEntity<ApiResponse<IdentityDto>> getIdentity(@PathVariable("id") String identityId) {
        IdentityDto dto = identityManagementService.getIdentity(identityId);
        return ResponseEntity.ok(ApiResponse.success("Identity record retrieved", dto));
    }

    @PutMapping("/identities/{id}")
    public ResponseEntity<ApiResponse<IdentityDto>> updateIdentity(
            @PathVariable("id") String identityId,
            @RequestBody IdentityUpdateRequest request) {
        IdentityDto dto = identityManagementService.updateIdentity(identityId, request);
        return ResponseEntity.ok(ApiResponse.success("Identity record updated", dto));
    }

    @DeleteMapping("/identities/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteIdentity(@PathVariable("id") String identityId) {
        identityManagementService.deleteIdentity(identityId);
        return ResponseEntity.ok(ApiResponse.success("Identity record deleted/suspended successfully", null));
    }

    @GetMapping("/customers/{id}")
    public ResponseEntity<ApiResponse<CustomerSummaryDto>> getCustomerSummary(@PathVariable("id") String customerId) {
        CustomerSummaryDto summary = identityManagementService.getCustomerSummary(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer identity profile summary retrieved", summary));
    }

    @PostMapping("/identities/profiles")
    public ResponseEntity<ApiResponse<PersonalProfileDto>> saveProfile(@Valid @RequestBody PersonalProfileRequest request) {
        PersonalProfileDto profile = personalProfileService.saveProfile(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Personal profile registered successfully", profile));
    }
}
