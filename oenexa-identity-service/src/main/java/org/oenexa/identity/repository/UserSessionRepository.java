package org.oenexa.identity.repository;

import org.oenexa.identity.entity.UserSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSessionEntity, Long> {
    Optional<UserSessionEntity> findBySessionToken(String sessionToken);
    List<UserSessionEntity> findByUserIdAndIsActiveTrue(Long userId);
}
