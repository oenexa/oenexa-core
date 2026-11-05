package org.oenexa.identity.repository;

import org.oenexa.identity.entity.PersonalProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PersonalProfileRepository extends JpaRepository<PersonalProfileEntity, Long> {
    Optional<PersonalProfileEntity> findByCustomerId(String customerId);
    Optional<PersonalProfileEntity> findByEmail(String email);
    List<PersonalProfileEntity> findByFullLegalNameIgnoreCaseAndDateOfBirth(String fullLegalName, LocalDate dateOfBirth);
}
