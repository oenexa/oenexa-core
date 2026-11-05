package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDate;

@Entity
@Table(name = "personal_profiles", indexes = {
        @Index(name = "idx_profile_customer", columnList = "customer_id", unique = true),
        @Index(name = "idx_profile_email", columnList = "email"),
        @Index(name = "idx_profile_phone", columnList = "phone")
})
@Getter
@Setter
@NoArgsConstructor
public class PersonalProfileEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false, unique = true, length = 64)
    private String customerId;

    @Column(name = "first_name", nullable = false, length = 64)
    private String firstName;

    @Column(name = "middle_name", length = 64)
    private String middleName;

    @Column(name = "last_name", nullable = false, length = 64)
    private String lastName;

    @Column(name = "full_legal_name", nullable = false, length = 192)
    private String fullLegalName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "gender", length = 16)
    private String gender;

    @Column(name = "nationality", nullable = false, length = 8)
    private String nationality;

    @Column(name = "dual_nationality", length = 8)
    private String dualNationality;

    @Column(name = "country_of_birth", length = 8)
    private String countryOfBirth;

    @Column(name = "city_of_birth", length = 64)
    private String cityOfBirth;

    @Column(name = "marital_status", length = 32)
    private String maritalStatus;

    @Column(name = "occupation", length = 64)
    private String occupation;

    @Column(name = "employment_status", length = 32)
    private String employmentStatus;

    @Column(name = "tax_residency", length = 8)
    private String taxResidency;

    @Column(name = "country_of_residence", nullable = false, length = 8)
    private String countryOfResidence;

    @Column(name = "email", nullable = false, length = 128)
    private String email;

    @Column(name = "phone", nullable = false, length = 32)
    private String phone;
}
