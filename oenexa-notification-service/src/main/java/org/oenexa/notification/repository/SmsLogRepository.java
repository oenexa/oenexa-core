package org.oenexa.notification.repository;

import org.oenexa.notification.entity.SmsLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SmsLogRepository extends JpaRepository<SmsLogEntity, Long> {
    List<SmsLogEntity> findByPhoneNumber(String phoneNumber);
    List<SmsLogEntity> findByNotificationId(Long notificationId);
}
