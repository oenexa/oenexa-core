package org.oenexa.identity.service;

import org.oenexa.identity.dto.CustomerSummaryDto;
import org.oenexa.identity.dto.IdentityCreationRequest;
import org.oenexa.identity.dto.IdentityDto;
import org.oenexa.identity.dto.IdentityUpdateRequest;

import java.util.List;

public interface IdentityManagementService {
    IdentityDto createIdentity(IdentityCreationRequest request);
    IdentityDto getIdentity(String identityId);
    IdentityDto updateIdentity(String identityId, IdentityUpdateRequest request);
    void deleteIdentity(String identityId);
    List<IdentityDto> getIdentitiesByCustomer(String customerId);
    CustomerSummaryDto getCustomerSummary(String customerId);
}
