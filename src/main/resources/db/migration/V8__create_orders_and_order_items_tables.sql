CREATE SEQUENCE order_number_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 1
    MINVALUE 1
    NO MAXVALUE
    CACHE 20;

CREATE TABLE orders
(
    id                  UUID          NOT NULL,
    order_no            VARCHAR(50)   NOT NULL,
    customer_id         UUID          NOT NULL,
    status              VARCHAR(30)   NOT NULL,
    currency            VARCHAR(3)    NOT NULL,
    total_amount        NUMERIC(12,2) NOT NULL DEFAULT 0,
    cancelled_at        TIMESTAMPTZ,
    cancellation_reason VARCHAR(255),
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_orders PRIMARY KEY (id),
    CONSTRAINT uk_orders_order_no UNIQUE (order_no),
    CONSTRAINT ck_orders_status
        CHECK (status IN (
                          'CREATED',
                          'INVENTORY_RESERVED',
                          'CONFIRMED',
                          'CANCELLED',
                          'PAYMENT_FAILED',
                          'SHIPPED',
                          'DELIVERED'
            )),
    CONSTRAINT ck_orders_total_amount_non_negative
        CHECK (total_amount >= 0),
    CONSTRAINT ck_orders_currency_uppercase
        CHECK (currency = UPPER(currency)),
    CONSTRAINT fk_orders_customer
        FOREIGN KEY (customer_id)
            REFERENCES customers (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_orders_customer_id_created_at
    ON orders (customer_id, created_at DESC);

CREATE INDEX idx_orders_status
    ON orders (status);

CREATE TABLE order_items
(
    id                 UUID          NOT NULL,
    order_id           UUID          NOT NULL,
    product_variant_id UUID          NOT NULL,
    sku                VARCHAR(100)  NOT NULL,
    product_name       VARCHAR(200)  NOT NULL,
    unit_price         NUMERIC(12,2) NOT NULL,
    currency           VARCHAR(3)    NOT NULL,
    quantity           INTEGER       NOT NULL,
    line_total         NUMERIC(12,2) NOT NULL,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_order_items PRIMARY KEY (id),
    CONSTRAINT uk_order_items_order_variant
        UNIQUE (order_id, product_variant_id),
    CONSTRAINT ck_order_items_quantity_positive
        CHECK (quantity > 0),
    CONSTRAINT ck_order_items_unit_price_non_negative
        CHECK (unit_price >= 0),
    CONSTRAINT ck_order_items_line_total_non_negative
        CHECK (line_total >= 0),
    CONSTRAINT ck_order_items_currency_uppercase
        CHECK (currency = UPPER(currency)),
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id)
            REFERENCES orders (id)
            ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product_variant
        FOREIGN KEY (product_variant_id)
            REFERENCES product_variants (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_order_items_order_id
    ON order_items (order_id);
