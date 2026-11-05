package org.oenexa.compliance.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FraudVector {
    ACCOUNT_TAKEOVER("Account Takeover & Session Hijacking"),
    CARDING_VELOCITY("Carding, BIN Mismatch & Rapid Successive Charge Attempts"),
    SYNTHETIC_IDENTITY("Synthetic Identity & False KYC Attestation"),
    BOT_AUTOMATION("Headless Automation & Scripted Bot Fraud"),
    TRANSACTIONAL_ANOMALY("Historical Baseline & Off-Hours Spending Spike"),
    CREDENTIAL_STUFFING("Distributed Multi-IP Brute Force & Credential Stuffing"),
    GEO_IMPOSSIBLE_TRAVEL("Impossible Geolocation Jump & Proxy Evasion");

    private final String description;
}
