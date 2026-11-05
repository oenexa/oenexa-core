package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "addresses", indexes = {
        @Index(name = "idx_address_id", columnList = "address_id", unique = true),
        @Index(name = "idx_address_customer", columnList = "customer_id")
})
@Getter
@Setter
@NoArgsConstructor
public class AddressEntity extends AuditableEntity {

    @Column(name = "address_id", nullable = false, unique = true, length = 64)
    private String addressId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "address_line_1", nullable = false, length = 128)
    private String addressLine1;

    @Column(name = "address_line_2", length = 128)
    private String addressLine2;

    @Column(name = "postal_code", nullable = false, length = 32)
    private String postalCode;

    @Column(name = "city", nullable = false, length = 64)
    private String city;

    @Column(name = "state", length = 64)
    private String state;

    @Column(name = "country", nullable = false, length = 8)
    private String country;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus = "PENDING";

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;
}
