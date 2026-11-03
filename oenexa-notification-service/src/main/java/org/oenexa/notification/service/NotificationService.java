package org.oenexa.notification.service;

import org.oenexa.notification.dto.DlqRecordDto;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.dto.TemplateRenderRequest;
import org.oenexa.notification.dto.TemplateRenderResponse;

import java.util.List;

public interface NotificationService {
    SendNotificationResponse sendNotification(SendNotificationRequest request);
    TemplateRenderResponse renderTemplate(TemplateRenderRequest request);
    List<DlqRecordDto> getActiveDlqRecords();
    boolean reprocessDlq(String dlqId);
    SendNotificationResponse getNotificationById(Long id);
    List<SendNotificationResponse> getNotificationsByUserId(Long userId);
}
