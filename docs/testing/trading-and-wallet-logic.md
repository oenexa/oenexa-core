# Core Business Logic: Matching Engine, Wallet, Payments & Banking

> Part of the [OENEXA Core Test & Logic Specification](./README.md).

### 3.4 Matching Engine Logic (`oenexa-matching-engine`)
- **LOGIC-MATCH-001 (Order book In-Memory Storage)**:
  - Two discrete priority queues: Bids (Buy orders sorted descending by price, ascending by timestamp) and Asks (Sell orders sorted ascending by price, ascending by timestamp).
- **LOGIC-MATCH-002 (Order Matching Algorithm - Price-Time Priority)**:
  - When incoming **BUY** order price $\ge$ the best Ask price:
    - Match price is set to Maker (resting Ask) price.
    - Trade executed for $\min(\text{buy.remaining}, \text{ask.remaining})$.
    - If Maker order is fully filled, pop from book.
    - If Taker order has remaining size, continue traversing Ask book until order price $<$ best Ask or book is empty.
    - Unmatched size added to Bids book.
  - When incoming **SELL** order price $\le$ best Bid price:
    - Match price is set to Maker (resting Bid) price.
    - Symmetric matching execution with Bids book.
- **LOGIC-MATCH-003 (Order Cancellation)**:
  - Searches order by Order ID in both Bids and Asks.
  - Removes order if present; returns false if already executed or non-existent.

---

### 3.5 Wallet & Balance Ledger (`oenexa-wallet-service`)
- **LOGIC-WAL-001 (Balance Locking Mechanism)**:
  - When placing limit orders: $\text{available} \leftarrow \text{available} - \text{lockAmount}$, $\text{locked} \leftarrow \text{locked} + \text{lockAmount}$.
  - Pre-condition: $\text{available} \ge \text{lockAmount}$, otherwise throws `InsufficientBalanceException`.
  - Invariant: $\text{total} = \text{available} + \text{locked}$ remains constant.
- **LOGIC-WAL-002 (Trade Settlement & Balance Unlocking)**:
  - On trade match: Locked balance is decremented by filled amount; acquired asset balance is credited.
- **LOGIC-WAL-003 (Deposit & Withdrawal State Machine)**:
  - `PENDING` $\rightarrow$ `PROCESSING` $\rightarrow$ `COMPLETED` or `FAILED`.
  - Withdrawals freeze available balance immediately to prevent double spending.
- **LOGIC-WAL-004 (7 Wallet Types Provisioning & Invariants - Step 12)**:
  - All 7 wallet types (`FIAT`, `CRYPTO`, `SPOT`, `MARGIN`, `FUTURES`, `EARN`, `REWARDS`) supported with unique constraint `(userId, walletType, currency)`.
  - Uppercase currency normalization (e.g., `btc` $\rightarrow$ `BTC`).
  - Auto-provisions companion `wallet_balances` record with `available = 0.0`, `locked = 0.0`, `total = 0.0`.
  - Rejects duplicate wallet provisioning with `DuplicateResourceException` (HTTP 409 Conflict).
- **LOGIC-WAL-005 (Wallet Lookup & Multi-Type Filtering - Step 12)**:
  - Query by Primary Key ID or UUID: Returns `WalletResponse` with companion balance; throws `ResourceNotFoundException` (HTTP 404) if missing.
  - Query by User ID with optional `WalletType` parameter: Returns filtered list or all wallets for user.
- **LOGIC-WAL-006 (Wallet Lifecycle State Machine - Step 12)**:
  - State machine transitions: `ACTIVE` $\leftrightarrow$ `FROZEN` $\rightarrow$ `SUSPENDED` $\rightarrow$ `CLOSED`.
  - Updates tracked via `updatedAt` audit timestamp.

---

### 3.6 Payments & Banking (`oenexa-payment-service` & `oenexa-banking-service`)
- **LOGIC-PAY-001 (Payment Fee Calculation)**:
  - CARD payments: 1.5% fee applied ($\text{amount} \times 0.015$), rounded half-up to 2 decimal places.
  - SEPA / ACH / Bank Transfers: 0% fee.
  - Rejects non-positive or null payment amounts with `IllegalArgumentException`.
- **LOGIC-PAY-002 (Payment Initiation State Machine)**:
  - Payments initialized in `INITIATED` status with unique UUID and creation timestamp.
- **LOGIC-BANK-001 (IBAN Validation Rule)**:
  - Strips whitespace, converts to uppercase.
  - Verifies length between 15 and 34 characters and matches pattern `^[A-Z]{2}[0-9A-Z]+$`.
- **LOGIC-BANK-002 (Transfer Initiation)**:
  - Enforces positive transfer amounts and non-blank currency code.
  - Initializes transfer with status `PENDING`.
