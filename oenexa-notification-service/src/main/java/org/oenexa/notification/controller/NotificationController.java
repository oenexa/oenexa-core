package org.oenexa.notification.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.notification.dto.DlqRecordDto;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.dto.TemplateRenderRequest;
import org.oenexa.notification.dto.TemplateRenderResponse;
import org.oenexa.notification.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping("/send")
    public ResponseEntity<ApiResponse<SendNotificationResponse>> sendNotification(
            @Valid @RequestBody SendNotificationRequest request
    ) {
        SendNotificationResponse response = notificationService.sendNotification(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Notification processed successfully", response));
    }

    @PostMapping("/render")
    public ResponseEntity<ApiResponse<TemplateRenderResponse>> renderTemplate(
            @Valid @RequestBody TemplateRenderRequest request
    ) {
        TemplateRenderResponse response = notificationService.renderTemplate(request);
        return ResponseEntity.ok(ApiResponse.success("Template rendered successfully", response));
    }

    @GetMapping("/dlq")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<DlqRecordDto>>> getDlqRecords() {
        List<DlqRecordDto> dlqRecords = notificationService.getActiveDlqRecords();
        return ResponseEntity.ok(ApiResponse.success("Active DLQ records retrieved", dlqRecords));
    }

    @PostMapping("/dlq/{dlqId}/reprocess")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Boolean>> reprocessDlq(
            @PathVariable("dlqId") String dlqId
    ) {
        boolean success = notificationService.reprocessDlq(dlqId);
        return ResponseEntity.ok(ApiResponse.success(
                success ? "DLQ record successfully reprocessed" : "DLQ reprocess failed",
                success
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SendNotificationResponse>> getNotificationById(
            @PathVariable("id") Long id
    ) {
        SendNotificationResponse response = notificationService.getNotificationById(id);
        return ResponseEntity.ok(ApiResponse.success("Notification retrieved", response));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<SendNotificationResponse>>> getNotificationsByUserId(
            @PathVariable("userId") Long userId
    ) {
        List<SendNotificationResponse> list = notificationService.getNotificationsByUserId(userId);
        return ResponseEntity.ok(ApiResponse.success("User notifications retrieved", list));
    }
}
