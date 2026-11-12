package org.oenexa.common.event;

public final class EventTopics {
    private EventTopics() {}

    // Legacy Topics
    public static final String USER_REGISTERED = "USER_REGISTERED";
    public static final String USER_LOGIN = "USER_LOGIN";
    public static final String KYC_SUBMITTED = "KYC_SUBMITTED";
    public static final String KYC_APPROVED = "KYC_APPROVED";
    public static final String WALLET_DEPOSIT = "WALLET_DEPOSIT";
    public static final String WALLET_WITHDRAWAL = "WALLET_WITHDRAWAL";
    public static final String TRANSFER_INITIATED = "TRANSFER_INITIATED";
    public static final String TRANSFER_COMPLETED = "TRANSFER_COMPLETED";
    public static final String ORDER_CREATED = "ORDER_CREATED";
    public static final String ORDER_FILLED = "ORDER_FILLED";
    public static final String TRADE_EXECUTED = "TRADE_EXECUTED";
    public static final String PAYMENT_PROCESSED = "PAYMENT_PROCESSED";
    public static final String SECURITY_ALERT = "SECURITY_ALERT";
    public static final String FRAUD_DETECTED = "FRAUD_DETECTED";

    // OENEXA Enterprise Compliance Platform Topics
    public static final String CUSTOMER_CREATED = "customer.created";
    public static final String CUSTOMER_UPDATED = "customer.updated";

    public static final String KYC_STARTED = "kyc.started";
    public static final String KYC_SUBMITTED_V2 = "kyc.submitted";
    public static final String KYC_APPROVED_V2 = "kyc.approved";
    public static final String KYC_REJECTED = "kyc.rejected";

    public static final String DOCUMENT_UPLOADED = "document.uploaded";
    public static final String DOCUMENT_APPROVED = "document.approved";
    public static final String DOCUMENT_REJECTED = "document.rejected";

    public static final String FACE_VERIFICATION_STARTED = "face.verification.started";
    public static final String FACE_VERIFICATION_COMPLETED = "face.verification.completed";

    public static final String AML_ALERT_CREATED = "aml.alert.created";
    public static final String AML_ALERT_CLOSED = "aml.alert.closed";
    public static final String SAR_FILED = "compliance.sar.filed";
    public static final String KYB_VERIFIED = "compliance.kyb.verified";
    public static final String KYB_REJECTED = "compliance.kyb.rejected";
    public static final String UBO_IDENTIFIED = "compliance.ubo.identified";
    public static final String TOPIC_KYB_EVENTS = "kyb-events";

    // Device & Geolocation Intelligence Events
    public static final String DEVICE_TELEMETRY_RECORDED = "compliance.device.telemetry_recorded";
    public static final String DEVICE_IMPOSSIBLE_TRAVEL = "compliance.device.impossible_travel_detected";
    public static final String DEVICE_TAMPERING_DETECTED = "compliance.device.tampering_detected";
    public static final String TOPIC_DEVICE_EVENTS = "device-events";

    // Blockchain & Travel Rule Intelligence Events
    public static final String BLOCKCHAIN_WALLET_SCREENED = "compliance.blockchain.wallet_screened";
    public static final String BLOCKCHAIN_SANCTION_DETECTED = "compliance.blockchain.sanction_exposure_detected";
    public static final String TRAVEL_RULE_INITIATED = "compliance.travelrule.initiated";
    public static final String TRAVEL_RULE_COMPLETED = "compliance.travelrule.completed";
    public static final String TOPIC_BLOCKCHAIN_COMPLIANCE_EVENTS = "blockchain-compliance-events";

    // Enterprise Fraud & Real-Time Risk Intelligence Events
    public static final String FRAUD_ALERT_CREATED = "fraud.alert.created";
    public static final String FRAUD_ALERT_CLOSED = "fraud.alert.closed";
    public static final String FRAUD_EVALUATED = "compliance.fraud.evaluated";
    public static final String FRAUD_HIGH_RISK_DETECTED = "compliance.fraud.high_risk_detected";
    public static final String FRAUD_ACTION_TRIGGERED = "compliance.fraud.action_triggered";
    public static final String TOPIC_FRAUD_EVENTS = "fraud-events";

    // Case Management & Regulatory Investigation Events
    public static final String COMPLIANCE_CASE_CREATED = "compliance.case.created";
    public static final String COMPLIANCE_CASE_STATUS_CHANGED = "compliance.case.status_changed";
    public static final String COMPLIANCE_CASE_ESCALATED = "compliance.case.escalated";
    public static final String COMPLIANCE_CASE_EVIDENCE_ATTACHED = "compliance.case.evidence_attached";
    public static final String COMPLIANCE_CASE_CLOSED = "compliance.case.closed";
    public static final String TOPIC_CASE_EVENTS = "case-events";

    public static final String RISK_UPDATED = "risk.updated";
    public static final String TRUST_UPDATED = "trust.updated";
    public static final String TRUST_EVALUATED = "compliance.trust.evaluated";
    public static final String GATEKEEPER_EVALUATED = "compliance.gatekeeper.evaluated";
    public static final String GATEKEEPER_ACCESS_PERMITTED = "compliance.gatekeeper.access_permitted";
    public static final String GATEKEEPER_ACCESS_DENIED = "compliance.gatekeeper.access_denied";
    public static final String TOPIC_GATEKEEPER_EVENTS = "gatekeeper-events";

    public static final String WALLET_CREATED = "wallet.created";
    public static final String WALLET_ASSIGNED = "wallet.assigned";
    public static final String WALLET_ACTIVATED = "wallet.activated";
    public static final String WALLET_RISK_UPDATED = "wallet.risk.updated";
    public static final String WALLET_DEPOSIT_COMPLETED = "wallet.deposit.completed";
    public static final String WALLET_WITHDRAWAL_INITIATED = "wallet.withdrawal.initiated";
    public static final String WALLET_WITHDRAWAL_COMPLETED = "wallet.withdrawal.completed";
    public static final String WALLET_ADDRESS_GENERATED = "wallet.address.generated";
    public static final String TOPIC_WALLET_EVENTS = "wallet-events";

    // Custody & Hot/Cold Architecture Topics (Phase 5)
    public static final String CUSTODY_VAULT_CREATED = "custody.vault.created";
    public static final String CUSTODY_SWEEP_INITIATED = "custody.sweep.initiated";
    public static final String CUSTODY_SWEEP_COMPLETED = "custody.sweep.completed";
    public static final String CUSTODY_REBALANCED = "custody.rebalanced";
    public static final String TOPIC_CUSTODY_EVENTS = "custody-events";

    // Phase 7 & 8: Blockchain Monitoring & Deposit Processing Topics
    public static final String DEPOSIT_DETECTED = "deposit.detected";
    public static final String DEPOSIT_PENDING = "deposit.pending";
    public static final String DEPOSIT_CONFIRMED = "deposit.confirmed";
    public static final String DEPOSIT_FAILED = "deposit.failed";
    public static final String BALANCE_UPDATED = "balance.updated";
    public static final String BLOCK_DETECTED = "blockchain.block.detected";
    public static final String TOPIC_DEPOSIT_EVENTS = "deposit-events";
    public static final String TOPIC_BLOCKCHAIN_EVENTS = "blockchain-events";

    // Phase 9, 10 & 11: Exchange Connectors, Market Data & Liquidity Routing Topics
    public static final String EXCHANGE_CONNECTED = "exchange.connected";
    public static final String EXCHANGE_DISCONNECTED = "exchange.disconnected";
    public static final String EXCHANGE_ORDER_PLACED = "exchange.order.placed";
    public static final String EXCHANGE_ORDER_FILLED = "exchange.order.filled";
    public static final String EXCHANGE_ORDER_CANCELLED = "exchange.order.cancelled";
    public static final String TOPIC_EXCHANGE_EVENTS = "exchange-events";

    public static final String MARKET_TICKER_UPDATED = "market.ticker.updated";
    public static final String MARKET_ORDERBOOK_UPDATED = "market.orderbook.updated";
    public static final String TOPIC_MARKET_DATA_EVENTS = "market-data-events";

    public static final String LIQUIDITY_ORDER_ROUTED = "liquidity.order.routed";
    public static final String LIQUIDITY_ORDER_SPLIT = "liquidity.order.split";
    public static final String LIQUIDITY_ORDER_EXECUTED = "liquidity.order.executed";
    public static final String TOPIC_LIQUIDITY_EVENTS = "liquidity-events";

    // Phase 12 & 14: Order Management System (OMS) & Multi-Exchange Settlement Topics
    public static final String OMS_ORDER_CREATED = "order.created";
    public static final String OMS_ORDER_ROUTED = "order.routed";
    public static final String OMS_ORDER_PARTIALLY_FILLED = "order.partially_filled";
    public static final String OMS_ORDER_FILLED = "order.filled";
    public static final String OMS_ORDER_CANCELLED = "order.cancelled";
    public static final String OMS_ORDER_FAILED = "order.failed";
    public static final String TOPIC_OMS_ORDER_EVENTS = "oms-order-events";

    public static final String SETTLEMENT_STARTED = "settlement.started";
    public static final String SETTLEMENT_COMPLETED = "settlement.completed";
    public static final String TOPIC_SETTLEMENT_EVENTS = "settlement-events";

    // Phase 15: Portfolio Management Topics
    public static final String PORTFOLIO_UPDATED = "portfolio.updated";
    public static final String PORTFOLIO_POSITION_CHANGED = "portfolio.position.changed";
    public static final String TOPIC_PORTFOLIO_EVENTS = "portfolio-events";

    // Phase 16: Multi-Stage Gated Withdrawal Topics
    public static final String WITHDRAWAL_REQUESTED = "withdrawal.requested";
    public static final String WITHDRAWAL_APPROVED = "withdrawal.approved";
    public static final String WITHDRAWAL_BROADCASTED = "withdrawal.broadcasted";
    public static final String WITHDRAWAL_CONFIRMED = "withdrawal.confirmed";
    public static final String WITHDRAWAL_REJECTED = "withdrawal.rejected";
    public static final String TOPIC_WITHDRAWAL_EVENTS = "withdrawal-events";

    // Internal Ledger Accounting Topics (Phase 6)
    public static final String DEPOSIT_CREDIT = "deposit.credit";
    public static final String TRADE_TRANSFER = "trade.transfer";
    public static final String WITHDRAWAL_DEBIT = "withdrawal.debit";
    public static final String LEDGER_ACCOUNT_CREATED = "ledger.account.created";
    public static final String LEDGER_JOURNAL_POSTED = "ledger.journal.posted";
    public static final String LEDGER_BALANCE_LOCKED = "ledger.balance.locked";
    public static final String LEDGER_BALANCE_UNLOCKED = "ledger.balance.unlocked";
    public static final String TOPIC_LEDGER_EVENTS = "ledger-events";

    public static final String TRANSACTION_CREATED = "transaction.created";
    public static final String TRANSACTION_SCREENED = "transaction.screened";
    public static final String TRANSACTION_BLOCKED = "transaction.blocked";

    public static final String ACCOUNT_ACTIVATED = "account.activated";
    public static final String ACCOUNT_SUSPENDED = "account.suspended";
    public static final String ACCOUNT_CLOSED = "account.closed";

    // Asset Management System Topics (Phase 3)
    public static final String ASSET_CREATED = "asset.created";
    public static final String ASSET_UPDATED = "asset.updated";
    public static final String ASSET_NETWORK_CONFIGURED = "asset.network.configured";
    public static final String ASSET_FEES_CONFIGURED = "asset.fees.configured";
    public static final String ASSET_STATUS_CHANGED = "asset.status.changed";
    public static final String TOPIC_ASSET_EVENTS = "asset-events";

    // Enterprise Kafka Topic Channels
    public static final String TOPIC_IDENTITY_EVENTS = "identity-events";
    public static final String TOPIC_KYC_EVENTS = "kyc-events";
    public static final String TOPIC_AML_EVENTS = "aml-events";
    public static final String TOPIC_DOCUMENT_EVENTS = "document-events";
    public static final String TOPIC_RISK_EVENTS = "risk-events";
    public static final String TOPIC_TRUST_EVENTS = "trust-events";
    public static final String TOPIC_AUDIT_EVENTS = "audit-events";

    // Enterprise Event Types
    public static final String IDENTITY_CREATED = "identity.created";
    public static final String IDENTITY_UPDATED = "identity.updated";
    public static final String IDENTITY_APPROVED = "identity.approved";
    public static final String IDENTITY_REJECTED = "identity.rejected";
    public static final String DOCUMENT_VERIFIED = "document.verified";
    public static final String BIOMETRIC_STARTED = "biometric.started";
    public static final String BIOMETRIC_COMPLETED = "biometric.completed";
    public static final String FACE_MATCH_SUCCESS = "face.match.success";
    public static final String FACE_MATCH_FAILED = "face.match.failed";
    public static final String KYC_REVIEW_REQUIRED = "kyc.review.required";
    public static final String RISK_CALCULATED = "risk.calculated";
    public static final String TRUST_CALCULATED = "trust.calculated";

    // Unified OENEXA Ecosystem Topics (Wave 2 Cross-Product Contracts)
    public static final String IDENTITY_USER_REGISTERED = "identity.user.registered";
    public static final String IDENTITY_USER_SUSPENDED = "identity.user.suspended";
    public static final String IDENTITY_MFA_CHANGED = "identity.mfa.changed";
    public static final String SECURITY_SESSION_REVOKED = "security.session.revoked";
    public static final String KYC_TIER_CHANGED = "kyc.tier.changed";

    public static final String CHAIN_DEPOSIT_CONFIRMED = "chain.deposit.confirmed";
    public static final String CHAIN_WITHDRAWAL_BROADCAST = "chain.withdrawal.broadcast";
    public static final String CHAIN_BLOCK_FINALIZED = "chain.block.finalized";

    public static final String PAYMENT_AUTHORIZED = "payment.authorized";
    public static final String PAYMENT_CAPTURED = "payment.captured";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String LEDGER_ENTRY_POSTED = "ledger.entry.posted";
    public static final String TOPIC_PAYMENT_EVENTS = "payment-events";

    public static final String OENGO_ORDER_PLACED = "oengo.order.placed";
    public static final String OENGO_ORDER_DISPATCHED = "oengo.order.dispatched";
    public static final String OENGO_ORDER_DELIVERED = "oengo.order.delivered";
    public static final String OENGO_MERCHANT_SETTLED = "oengo.merchant.settled";
    public static final String TOPIC_OENGO_EVENTS = "oengo-events";

    public static final String AI_SCAN_COMPLETED = "ai.scan.completed";
    public static final String AI_SECURITY_FINDING_DETECTED = "ai.security.finding.detected";
    public static final String AI_USAGE_METERED = "ai.usage.metered";
    public static final String TOPIC_AI_EVENTS = "ai-events";

    public static final String NOTIFICATION_DISPATCH = "notification.dispatch";
    public static final String TOPIC_NOTIFICATION_EVENTS = "notification-events";
    public static final String AUDIT_EVENTS = "audit.events";

    public static String dlqTopic(String topic) {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("Kafka topic name must not be blank");
        }
        return topic.endsWith(".dlq") ? topic : topic + ".dlq";
    }
}
