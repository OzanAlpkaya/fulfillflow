CREATE TABLE products
(
    id          UUID         NOT NULL,
    name        VARCHAR(200) NOT NULL,
    description TEXT,
    brand       VARCHAR(100),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_products PRIMARY KEY (id)
);

CREATE TABLE product_variants
(
    id          UUID          NOT NULL,
    product_id  UUID          NOT NULL,
    sku         VARCHAR(100)  NOT NULL,
    name        VARCHAR(200)  NOT NULL,
    price       NUMERIC(12,2) NOT NULL,
    currency    CHAR(3)       NOT NULL,
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product_variants PRIMARY KEY (id),
    CONSTRAINT uk_product_variants_sku UNIQUE (sku),
    CONSTRAINT ck_product_variants_price_non_negative CHECK (price >= 0),
    CONSTRAINT ck_product_variants_currency_uppercase
        CHECK (currency = UPPER(currency)),
    CONSTRAINT fk_product_variants_product
        FOREIGN KEY (product_id)
            REFERENCES products (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_product_variants_product_id
    ON product_variants (product_id);