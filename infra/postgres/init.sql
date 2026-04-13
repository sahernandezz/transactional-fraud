-- PayFlow Database Schema
-- PostgreSQL 16

-- ============================================================
-- TRANSACTIONS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS transactions (
    id              VARCHAR(36)    PRIMARY KEY,
    user_id         VARCHAR(50)    NOT NULL,
    amount          DECIMAL(15, 2) NOT NULL,
    currency        VARCHAR(3)     NOT NULL DEFAULT 'USD',
    merchant_name   VARCHAR(100),
    merchant_category VARCHAR(50),
    country         VARCHAR(50),
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    card_last4      VARCHAR(4),
    status          VARCHAR(20)    NOT NULL DEFAULT 'APPROVED',
    created_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    processed_at    TIMESTAMP
);

-- ============================================================
-- FRAUD ALERTS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS fraud_alerts (
    id                  VARCHAR(36)    PRIMARY KEY,
    transaction_id      VARCHAR(36)    NOT NULL,
    user_id             VARCHAR(50)    NOT NULL,
    risk_level          VARCHAR(20)    NOT NULL,
    risk_score          INTEGER        NOT NULL,
    triggered_rules     TEXT,
    transaction_amount  DECIMAL(15, 2),
    country             VARCHAR(50),
    detected_at         TIMESTAMP      NOT NULL DEFAULT NOW()
);

-- ============================================================
-- INDEXES
-- ============================================================
CREATE INDEX idx_tx_user_id     ON transactions(user_id);
CREATE INDEX idx_tx_created_at  ON transactions(created_at DESC);
CREATE INDEX idx_tx_status      ON transactions(status);

CREATE INDEX idx_fa_tx_id       ON fraud_alerts(transaction_id);
CREATE INDEX idx_fa_detected_at ON fraud_alerts(detected_at DESC);
CREATE INDEX idx_fa_risk_level  ON fraud_alerts(risk_level);

