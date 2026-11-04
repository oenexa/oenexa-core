package org.oenexa.identity.repository;

import org.oenexa.identity.entity.IdentityGraphEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IdentityGraphRepository extends JpaRepository<IdentityGraphEntity, Long> {
    List<IdentityGraphEntity> findBySourceCustomerId(String sourceCustomerId);
    List<IdentityGraphEntity> findByTargetCustomerId(String targetCustomerId);
}
