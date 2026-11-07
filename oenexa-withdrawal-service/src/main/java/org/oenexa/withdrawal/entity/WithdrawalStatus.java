package org.oenexa.withdrawal.entity;

public enum WithdrawalStatus {
    REQUESTED,
    PENDING_2FA,
    PENDING_WHITELIST,
    PENDING_COMPLIANCE,
    PENDING_ADMIN_APPROVAL,
    APPROVED,
    SIGNING,
    BROADCASTED,
    CONFIRMED,
    COMPLETED,
    REJECTED,
    BLOCKED
}
