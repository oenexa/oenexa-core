package org.oenexa.identity.repository;

import org.oenexa.identity.entity.LoginAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoginAuditRepository extends JpaRepository<LoginAuditEntity, Long> {
    List<LoginAuditEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
}
