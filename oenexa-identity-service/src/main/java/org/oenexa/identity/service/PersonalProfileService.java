package org.oenexa.identity.service;

import org.oenexa.identity.dto.PersonalProfileDto;
import org.oenexa.identity.dto.PersonalProfileRequest;

public interface PersonalProfileService {
    PersonalProfileDto saveProfile(PersonalProfileRequest request);
    PersonalProfileDto getProfile(String customerId);
}
