package org.oenexa.identity.repository;

import org.oenexa.identity.entity.AddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AddressRepository extends JpaRepository<AddressEntity, Long> {
    Optional<AddressEntity> findByAddressId(String addressId);
    List<AddressEntity> findByCustomerId(String customerId);
}
