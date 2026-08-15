-- Sprint 3 deferred addresses to this sprint: the risk heuristic needs to
-- compare the billing and shipping country. Every column is nullable so the
-- orders written by Sprint 3 stay valid; the mismatch rule only fires when both
-- countries are actually known.
ALTER TABLE orders
    ADD COLUMN billing_line1        VARCHAR(200),
    ADD COLUMN billing_city         VARCHAR(100),
    ADD COLUMN billing_postal_code  VARCHAR(20),
    ADD COLUMN billing_country      VARCHAR(2),
    ADD COLUMN shipping_line1       VARCHAR(200),
    ADD COLUMN shipping_city        VARCHAR(100),
    ADD COLUMN shipping_postal_code VARCHAR(20),
    ADD COLUMN shipping_country     VARCHAR(2);

ALTER TABLE orders
    ADD CONSTRAINT ck_orders_billing_country_uppercase
        CHECK (billing_country = UPPER(billing_country)),
    ADD CONSTRAINT ck_orders_shipping_country_uppercase
        CHECK (shipping_country = UPPER(shipping_country));

CREATE SEQUENCE payment_reference_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 1
    MINVALUE 1
    NO MAXVALUE
    CACHE 20;

CREATE TABLE payments
(
    id             UUID          NOT NULL,
    order_id       UUID          NOT NULL,
    customer_id    UUID          NOT NULL,
    reference      VARCHAR(50)   NOT NULL,
    status         VARCHAR(30)   NOT NULL,
    method         VARCHAR(30)   NOT NULL,
    method_token   VARCHAR(100)  NOT NULL,
    amount         NUMERIC(12,2) NOT NULL,
    currency       VARCHAR(3)    NOT NULL,
    authorized_at  TIMESTAMPTZ,
    captured_at    TIMESTAMPTZ,
    failed_at      TIMESTAMPTZ,
    failure_reason VARCHAR(255),
    version        BIGINT        NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_payments PRIMARY KEY (id),
    CONSTRAINT uk_payments_reference UNIQUE (reference),
    CONSTRAINT ck_payments_status
        CHECK (status IN (
                          'PENDING',
                          'PENDING_REVIEW',
                          'AUTHORIZED',
                          'CAPTURED',
                          'FAILED',
                          'CANCELLED',
                          'REFUNDED',
                          'PARTIALLY_REFUNDED'
            )),
    CONSTRAINT ck_payments_method
        CHECK (method IN ('CARD', 'BANK_TRANSFER', 'WALLET')),
    CONSTRAINT ck_payments_amount_positive
        CHECK (amount > 0),
    CONSTRAINT ck_payments_currency_uppercase
        CHECK (currency = UPPER(currency)),
    CONSTRAINT fk_payments_order
        FOREIGN KEY (order_id)
            REFERENCES orders (id)
            ON DELETE RESTRICT,
    CONSTRAINT fk_payments_customer
        FOREIGN KEY (customer_id)
            REFERENCES customers (id)
            ON DELETE RESTRICT
);

-- "The same order can't be paid twice", enforced by the database rather than by
-- the service alone, so two concurrent requests cannot both get through the
-- check. FAILED and CANCELLED payments are history and leave the order open to
-- a fresh attempt; every other status is an open or settled payment.
CREATE UNIQUE INDEX uk_payments_one_open_per_order
    ON payments (order_id)
    WHERE status NOT IN ('FAILED', 'CANCELLED');

CREATE INDEX idx_payments_customer_id_created_at
    ON payments (customer_id, created_at DESC);

CREATE INDEX idx_payments_status
    ON payments (status);

-- customer_id and method_token are copied from the parent payment on purpose:
-- the "consecutive failed attempts with the same payment method" risk rule
-- reads this table by instrument, and denormalising keeps that an index scan
-- rather than a join back through payments.
CREATE TABLE payment_attempts
(
    id                 UUID         NOT NULL,
    payment_id         UUID         NOT NULL,
    customer_id        UUID         NOT NULL,
    method_token       VARCHAR(100) NOT NULL,
    attempt_no         INTEGER      NOT NULL,
    outcome            VARCHAR(20)  NOT NULL,
    provider_reference VARCHAR(100),
    provider_code      VARCHAR(50),
    message            VARCHAR(255),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_payment_attempts PRIMARY KEY (id),
    CONSTRAINT uk_payment_attempts_payment_attempt_no
        UNIQUE (payment_id, attempt_no),
    CONSTRAINT ck_payment_attempts_attempt_no_positive
        CHECK (attempt_no > 0),
    CONSTRAINT ck_payment_attempts_outcome
        CHECK (outcome IN ('AUTHORIZED', 'DECLINED', 'TIMEOUT', 'ERROR')),
    CONSTRAINT fk_payment_attempts_payment
        FOREIGN KEY (payment_id)
            REFERENCES payments (id)
            ON DELETE CASCADE
);

CREATE INDEX idx_payment_attempts_payment_id
    ON payment_attempts (payment_id);

CREATE INDEX idx_payment_attempts_instrument
    ON payment_attempts (customer_id, method_token, created_at DESC);

-- Written for every payment, whether or not the LLM was ever consulted. The
-- heuristic layer is what produces score, band and decision; the llm_* columns
-- stay null unless the score landed in the review band and the client was
-- enabled.
CREATE TABLE risk_assessments
(
    id                 UUID         NOT NULL,
    payment_id         UUID         NOT NULL,
    score              NUMERIC(4,3) NOT NULL,
    band               VARCHAR(10)  NOT NULL,
    decision           VARCHAR(20)  NOT NULL,
    llm_invoked        BOOLEAN      NOT NULL DEFAULT FALSE,
    llm_recommendation VARCHAR(10),
    llm_explanation    TEXT,
    llm_model          VARCHAR(100),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_risk_assessments PRIMARY KEY (id),
    CONSTRAINT uk_risk_assessments_payment UNIQUE (payment_id),
    CONSTRAINT ck_risk_assessments_score_range
        CHECK (score >= 0 AND score <= 1),
    CONSTRAINT ck_risk_assessments_band
        CHECK (band IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_risk_assessments_decision
        CHECK (decision IN ('AUTO_APPROVE', 'MANUAL_REVIEW', 'AUTO_DECLINE')),
    CONSTRAINT ck_risk_assessments_llm_recommendation
        CHECK (llm_recommendation IN ('APPROVE', 'HOLD', 'DECLINE')),
    -- An explanation or a recommendation without a call is a contradiction.
    CONSTRAINT ck_risk_assessments_llm_fields_require_invocation
        CHECK (llm_invoked OR (
            llm_recommendation IS NULL
                AND llm_explanation IS NULL
                AND llm_model IS NULL
            )),
    CONSTRAINT fk_risk_assessments_payment
        FOREIGN KEY (payment_id)
            REFERENCES payments (id)
            ON DELETE CASCADE
);

-- Which rules fired, and what each contributed to the score. Kept as rows
-- rather than a serialised blob so a fired rule stays queryable.
CREATE TABLE risk_assessment_rules
(
    id                 UUID         NOT NULL,
    risk_assessment_id UUID         NOT NULL,
    rule               VARCHAR(50)  NOT NULL,
    weight             NUMERIC(4,3) NOT NULL,
    detail             VARCHAR(255),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_risk_assessment_rules PRIMARY KEY (id),
    CONSTRAINT uk_risk_assessment_rules_assessment_rule
        UNIQUE (risk_assessment_id, rule),
    CONSTRAINT ck_risk_assessment_rules_weight_range
        CHECK (weight >= 0 AND weight <= 1),
    CONSTRAINT ck_risk_assessment_rules_rule
        CHECK (rule IN (
                        'HIGH_ORDER_AMOUNT',
                        'CUSTOMER_ORDER_VELOCITY',
                        'BILLING_SHIPPING_COUNTRY_MISMATCH',
                        'CONSECUTIVE_FAILED_ATTEMPTS',
                        'NEW_CUSTOMER_HIGH_AMOUNT'
            )),
    CONSTRAINT fk_risk_assessment_rules_assessment
        FOREIGN KEY (risk_assessment_id)
            REFERENCES risk_assessments (id)
            ON DELETE CASCADE
);

CREATE INDEX idx_risk_assessment_rules_assessment_id
    ON risk_assessment_rules (risk_assessment_id);
