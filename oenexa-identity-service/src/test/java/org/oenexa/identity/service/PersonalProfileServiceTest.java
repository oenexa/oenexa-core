package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.PersonalProfileDto;
import org.oenexa.identity.dto.PersonalProfileRequest;
import org.oenexa.identity.repository.fake.InMemoryIdentityCoreRepos.FakePersonalProfileRepository;
import org.oenexa.identity.service.impl.PersonalProfileServiceImpl;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonalProfileServiceTest {

    private FakePersonalProfileRepository profileRepo;
    private PersonalProfileService profileService;

    @BeforeEach
    void setUp() {
        profileRepo = new FakePersonalProfileRepository();
        profileService = new PersonalProfileServiceImpl(profileRepo);
    }

    @Test
    @DisplayName("Given valid profile request with null fullLegalName, When saveProfile is called, Then fullLegalName is computed and saved")
    void testSaveProfile_ComputedName() {
        PersonalProfileRequest request = new PersonalProfileRequest(
                "cust-prof-1", "John", "David", "Doe", null,
                LocalDate.of(1985, 5, 20), "MALE", "USA", "GBR", "USA", "Chicago",
                "MARRIED", "Architect", "EMPLOYED", "USA", "USA", "john.doe@oenexa.com", "+13125550199"
        );

        PersonalProfileDto dto = profileService.saveProfile(request);

        assertThat(dto.customerId()).isEqualTo("cust-prof-1");
        assertThat(dto.fullLegalName()).isEqualTo("John David Doe");
        assertThat(dto.dualNationality()).isEqualTo("GBR");

        PersonalProfileDto retrieved = profileService.getProfile("cust-prof-1");
        assertThat(retrieved.email()).isEqualTo("john.doe@oenexa.com");
    }

    @Test
    @DisplayName("Given valid profile request with middleName null and explicit legal name, When saveProfile is called, Then saved correctly")
    void testSaveProfile_NullMiddleName() {
        PersonalProfileRequest request = new PersonalProfileRequest(
                "cust-prof-2", "Jane", null, "Doe", "Jane Doe",
                LocalDate.of(1992, 8, 15), "FEMALE", "CAN", null, "CAN", "Toronto",
                "SINGLE", "Engineer", "EMPLOYED", "CAN", "CAN", "jane.doe@oenexa.com", "+14165550123"
        );

        PersonalProfileDto dto = profileService.saveProfile(request);

        assertThat(dto.middleName()).isNull();
        assertThat(dto.dualNationality()).isNull();
        assertThat(dto.fullLegalName()).isEqualTo("Jane Doe");
    }

    @Test
    @DisplayName("Given valid profile request with blank legal name and null middle name, When saveProfile is called, Then fullLegalName is composed")
    void testSaveProfile_BlankLegalNameAndNullMiddle() {
        PersonalProfileRequest request = new PersonalProfileRequest(
                "cust-prof-3", "Bob", null, "Smith", "",
                LocalDate.of(1980, 2, 2), "MALE", "USA", null, null, null, null, null, null, null, "USA", "bob@oenexa.com", "+1"
        );
        PersonalProfileDto dto = profileService.saveProfile(request);
        assertThat(dto.fullLegalName()).isEqualTo("Bob Smith");
    }

    @Test
    @DisplayName("Given profile with null dates, When getProfile is called, Then default timestamps are provided")
    void testGetProfile_NullTimestamps() {
        profileRepo.autoSetDates = false;
        PersonalProfileRequest request = new PersonalProfileRequest(
                "cust-prof-nodates", "Dan", null, "Vance", "Dan Vance",
                LocalDate.of(1980, 2, 2), "MALE", "USA", null, null, null, null, null, null, null, "USA", "dan@oenexa.com", "+1"
        );
        PersonalProfileDto dto = profileService.saveProfile(request);
        assertThat(dto.createdAt()).isNotNull();
        assertThat(dto.updatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Given non-existent customer profile, When getProfile is called, Then ResourceNotFoundException is thrown")
    void testGetProfile_NotFound() {
        assertThatThrownBy(() -> profileService.getProfile("NON_EXISTENT"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
