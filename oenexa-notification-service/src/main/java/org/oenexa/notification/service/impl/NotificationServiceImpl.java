package org.oenexa.notification.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.notification.dto.*;
import org.oenexa.notification.entity.DlqRecordEntity;
import org.oenexa.notification.entity.NotificationChannel;
import org.oenexa.notification.entity.NotificationEntity;
import org.oenexa.notification.entity.NotificationStatus;
import org.oenexa.notification.repository.DlqRecordRepository;
import org.oenexa.notification.repository.NotificationRepository;
import org.oenexa.notification.service.EmailService;
import org.oenexa.notification.service.NotificationService;
import org.oenexa.notification.service.PushNotificationService;
import org.oenexa.notification.service.SmsService;
import org.oenexa.notification.template.TemplateEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final TemplateEngine templateEngine;
    private final EmailService emailService;
    private final SmsService smsService;
    private final PushNotificationService pushNotificationService;
    private final NotificationRepository notificationRepository;
    private final DlqRecordRepository dlqRecordRepository;

    public NotificationServiceImpl() {
        this.templateEngine = null;
        this.emailService = null;
        this.smsService = null;
        this.pushNotificationService = null;
        this.notificationRepository = null;
        this.dlqRecordRepository = null;
    }

    @Override
    @Transactional
    public SendNotificationResponse sendNotification(SendNotificationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SendNotificationRequest cannot be null");
        }
        if (request.getChannel() == null) {
            throw new IllegalArgumentException("Notification channel is required");
        }
        if (request.getRecipient() == null || request.getRecipient().isBlank()) {
            throw new IllegalArgumentException("Recipient cannot be empty");
        }

        // 1. Template Rendering
        String renderedContent;
        String subject = request.getSubject();

        if (request.getTemplate() != null) {
            renderedContent = templateEngine != null ? 
                    templateEngine.render(request.getTemplate(), request.getVariables()) : 
                    request.getTemplate().getTemplateBody();
            if (subject == null || subject.isBlank()) {
                subject = request.getTemplate().getDefaultSubject();
            }
        } else {
            renderedContent = templateEngine != null && request.getRawContent() != null ? 
                    templateEngine.renderRaw(request.getRawContent(), request.getVariables()) : 
                    (request.getRawContent() != null ? request.getRawContent() : "");
            if (subject == null || subject.isBlank()) {
                subject = "OENEXA Notification";
            }
        }

        // 2. Initial Notification Record
        NotificationEntity entity = NotificationEntity.builder()
                .userId(request.getUserId())
                .channel(request.getChannel())
                .recipient(request.getRecipient())
                .subject(subject)
                .renderedContent(renderedContent)
                .status(NotificationStatus.PENDING)
                .retryCount(0)
                .build();

        if (notificationRepository != null) {
            entity = notificationRepository.save(entity);
        }

        Long notificationId = entity.getId();
        boolean dispatchSuccess = false;
        String providerUsed = "UNKNOWN";

        // 3. Multi-Provider Channel Execution
        if (request.getChannel() == NotificationChannel.EMAIL) {
            if (emailService != null) {
                dispatchSuccess = emailService.sendEmail(request.getRecipient(), subject, renderedContent, notificationId);
                providerUsed = emailService.getLastUsedProvider();
            }
        } else if (request.getChannel() == NotificationChannel.SMS) {
            if (smsService != null) {
                dispatchSuccess = smsService.sendSms(request.getRecipient(), renderedContent, notificationId);
                providerUsed = smsService.getLastUsedProvider();
            }
        } else if (request.getChannel() == NotificationChannel.PUSH) {
            if (pushNotificationService != null) {
                dispatchSuccess = pushNotificationService.sendPush(request.getRecipient(), subject, renderedContent, notificationId);
                providerUsed = pushNotificationService.getLastUsedProvider();
            }
        }

        // 4. State Transition & DLQ Fallback Handling
        if (dispatchSuccess) {
            entity.setStatus(NotificationStatus.SENT);
            entity.setProviderUsed(providerUsed);
            log.info("Notification [{}] successfully dispatched via {} ({})", 
                    entity.getId(), request.getChannel(), providerUsed);
        } else {
            entity.setStatus(NotificationStatus.FAILED_DLQ);
            entity.setRetryCount(entity.getRetryCount() + 1);
            entity.setDlqReason("Exhausted all available providers for channel " + request.getChannel());
            log.error("Notification [{}] dispatch failed completely. Forwarding to Dead-Letter Queue (DLQ)...", entity.getId());

            if (dlqRecordRepository != null) {
                String dlqId = "DLQ-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
                DlqRecordEntity dlqRecord = DlqRecordEntity.builder()
                        .dlqId(dlqId)
                        .originalNotificationId(entity.getId())
                        .channel(request.getChannel())
                        .recipient(request.getRecipient())
                        .payload(renderedContent)
                        .retryCount(entity.getRetryCount())
                        .failureReason(entity.getDlqReason())
                        .resolved(false)
                        .build();
                dlqRecordRepository.save(dlqRecord);
            }
        }

        if (notificationRepository != null) {
            entity = notificationRepository.save(entity);
        }

        return mapToResponse(entity);
    }

    @Override
    public TemplateRenderResponse renderTemplate(TemplateRenderRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("TemplateRenderRequest cannot be null");
        }

        String renderedBody;
        String subject;

        if (request.getTemplate() != null) {
            renderedBody = templateEngine != null ? 
                    templateEngine.render(request.getTemplate(), request.getVariables()) : 
                    request.getTemplate().getTemplateBody();
            subject = request.getTemplate().getDefaultSubject();
        } else if (request.getRawTemplate() != null) {
            renderedBody = templateEngine != null ? 
                    templateEngine.renderRaw(request.getRawTemplate(), request.getVariables()) : 
                    request.getRawTemplate();
            subject = "Custom Notification";
        } else {
            renderedBody = "";
            subject = "Notification";
        }

        return TemplateRenderResponse.builder()
                .subject(subject)
                .renderedBody(renderedBody)
                .build();
    }

    @Override
    public List<DlqRecordDto> getActiveDlqRecords() {
        if (dlqRecordRepository == null) {
            return Collections.emptyList();
        }
        return dlqRecordRepository.findByResolvedFalse().stream()
                .map(this::mapDlqToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public boolean reprocessDlq(String dlqId) {
        if (dlqRecordRepository == null) {
            return false;
        }

        DlqRecordEntity dlqRecord = dlqRecordRepository.findByDlqId(dlqId)
                .orElseThrow(() -> new IllegalArgumentException("DLQ record not found with id: " + dlqId));

        if (Boolean.TRUE.equals(dlqRecord.getResolved())) {
            log.info("DLQ record [{}] is already resolved", dlqId);
            return true;
        }

        dlqRecord.setRetryCount(dlqRecord.getRetryCount() + 1);

        boolean retrySuccess = false;
        if (dlqRecord.getChannel() == NotificationChannel.EMAIL && emailService != null) {
            retrySuccess = emailService.sendEmail(dlqRecord.getRecipient(), "OENEXA Notification Retry", dlqRecord.getPayload(), dlqRecord.getOriginalNotificationId());
        } else if (dlqRecord.getChannel() == NotificationChannel.SMS && smsService != null) {
            retrySuccess = smsService.sendSms(dlqRecord.getRecipient(), dlqRecord.getPayload(), dlqRecord.getOriginalNotificationId());
        } else if (dlqRecord.getChannel() == NotificationChannel.PUSH && pushNotificationService != null) {
            retrySuccess = pushNotificationService.sendPush(dlqRecord.getRecipient(), "OENEXA Retry", dlqRecord.getPayload(), dlqRecord.getOriginalNotificationId());
        }

        if (retrySuccess) {
            dlqRecord.setResolved(true);
            dlqRecordRepository.save(dlqRecord);

            if (notificationRepository != null && dlqRecord.getOriginalNotificationId() != null) {
                notificationRepository.findById(dlqRecord.getOriginalNotificationId()).ifPresent(orig -> {
                    orig.setStatus(NotificationStatus.SENT);
                    orig.setDlqReason(null);
                    notificationRepository.save(orig);
                });
            }
            log.info("DLQ record [{}] successfully reprocessed and resolved", dlqId);
            return true;
        } else {
            dlqRecordRepository.save(dlqRecord);
            log.warn("DLQ record [{}] retry attempt failed again", dlqId);
            return false;
        }
    }

    @Override
    public SendNotificationResponse getNotificationById(Long id) {
        if (notificationRepository == null) {
            return null;
        }
        return notificationRepository.findById(id)
                .map(this::mapToResponse)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found with id: " + id));
    }

    @Override
    public List<SendNotificationResponse> getNotificationsByUserId(Long userId) {
        if (notificationRepository == null) {
            return Collections.emptyList();
        }
        return notificationRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private SendNotificationResponse mapToResponse(NotificationEntity entity) {
        return SendNotificationResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .userId(entity.getUserId())
                .channel(entity.getChannel())
                .recipient(entity.getRecipient())
                .subject(entity.getSubject())
                .renderedContent(entity.getRenderedContent())
                .status(entity.getStatus())
                .providerUsed(entity.getProviderUsed())
                .retryCount(entity.getRetryCount())
                .dlqReason(entity.getDlqReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private DlqRecordDto mapDlqToDto(DlqRecordEntity dlq) {
        return DlqRecordDto.builder()
                .id(dlq.getId())
                .dlqId(dlq.getDlqId())
                .originalNotificationId(dlq.getOriginalNotificationId())
                .channel(dlq.getChannel())
                .recipient(dlq.getRecipient())
                .payload(dlq.getPayload())
                .retryCount(dlq.getRetryCount())
                .failureReason(dlq.getFailureReason())
                .resolved(dlq.getResolved())
                .createdAt(dlq.getCreatedAt())
                .build();
    }
}
