package org.oenexa.notification.repository;

import org.oenexa.notification.entity.EmailLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmailLogRepository extends JpaRepository<EmailLogEntity, Long> {
    List<EmailLogEntity> findByRecipientEmail(String recipientEmail);
    List<EmailLogEntity> findByNotificationId(Long notificationId);
}
