package org.oenexa.common.constant;

public enum FraudType {
    IDENTITY_FRAUD("Identity Fraud - Stolen or forged credential presentation"),
    DEEPFAKE("Deepfake Detection - Synthetic biometric presentation or liveness injection"),
    BOT_AUTOMATION("Bot Detection - Headless browser or script automation"),
    SYNTHETIC_IDENTITY("Synthetic Identity - Fabricated national ID and credit profile"),
    ACCOUNT_TAKEOVER("Account Takeover (ATO) - Credential stuffing or anomalous session hijack"),
    REFERRAL_ABUSE("Referral Abuse - Sybil ring creation for promotional bonuses"),
    PROMOTION_ABUSE("Promotion Abuse - Exploitation of platform promotional credits"),
    MERCHANT_FRAUD("Merchant Fraud - Chargeback cycling or fictitious storefront activity"),
    TRANSACTION_FRAUD("Transaction Fraud - Unauthorized payment card or token usage");

    private final String description;

    FraudType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
