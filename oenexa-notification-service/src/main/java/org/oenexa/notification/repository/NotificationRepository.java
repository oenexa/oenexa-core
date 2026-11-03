package org.oenexa.notification.repository;

import org.oenexa.notification.entity.NotificationEntity;
import org.oenexa.notification.entity.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {
    Optional<NotificationEntity> findByUuid(String uuid);
    List<NotificationEntity> findByUserId(Long userId);
    List<NotificationEntity> findByStatus(NotificationStatus status);
}
