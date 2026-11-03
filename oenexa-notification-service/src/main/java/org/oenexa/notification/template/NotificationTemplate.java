package org.oenexa.notification.template;

import lombok.Getter;

@Getter
public enum NotificationTemplate {
    OTP_VERIFICATION(
            "OENEXA Security Verification",
            "Your OENEXA security verification code is {{code}}. Valid for {{ttlMinutes}} minutes."
    ),
    ORDER_FILLED(
            "OENEXA Order Execution Filled",
            "Your order #{{orderId}} for {{amount}} {{asset}} has been filled at price {{price}} USDT."
    ),
    DEPOSIT_CONFIRMED(
            "Deposit Confirmed",
            "Deposit of {{amount}} {{currency}} confirmed. TxHash: {{txHash}}."
    ),
    WITHDRAWAL_CONFIRMED(
            "Withdrawal Processed",
            "Withdrawal of {{amount}} {{currency}} processed to {{destination}}."
    ),
    KYC_STATUS_UPDATE(
            "KYC Compliance Status Update",
            "Your KYC verification status has been updated to {{status}}. Assigned Tier: {{tier}}."
    ),
    SECURITY_ALERT(
            "OENEXA Security Warning",
            "Security alert: {{eventDescription}} detected on your account at {{timestamp}}."
    );

    private final String defaultSubject;
    private final String templateBody;

    NotificationTemplate(String defaultSubject, String templateBody) {
        this.defaultSubject = defaultSubject;
        this.templateBody = templateBody;
    }
}
