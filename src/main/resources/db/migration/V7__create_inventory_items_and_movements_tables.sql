CREATE TABLE inventory_items
(
    id                 UUID        NOT NULL,
    warehouse_id       UUID        NOT NULL,
    product_variant_id UUID        NOT NULL,
    available_quantity INTEGER     NOT NULL DEFAULT 0,
    reserved_quantity  INTEGER     NOT NULL DEFAULT 0,
    version            BIGINT      NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory_items PRIMARY KEY (id),
    CONSTRAINT uk_inventory_items_warehouse_variant
        UNIQUE (warehouse_id, product_variant_id),
    CONSTRAINT ck_inventory_items_available_non_negative
        CHECK (available_quantity >= 0),
    CONSTRAINT ck_inventory_items_reserved_non_negative
        CHECK (reserved_quantity >= 0),
    CONSTRAINT fk_inventory_items_warehouse
        FOREIGN KEY (warehouse_id)
            REFERENCES warehouses (id)
            ON DELETE RESTRICT,
    CONSTRAINT fk_inventory_items_product_variant
        FOREIGN KEY (product_variant_id)
            REFERENCES product_variants (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_inventory_items_warehouse_id
    ON inventory_items (warehouse_id);

CREATE INDEX idx_inventory_items_product_variant_id
    ON inventory_items (product_variant_id);

CREATE TABLE inventory_movements
(
    id                       UUID         NOT NULL,
    inventory_item_id        UUID         NOT NULL,
    movement_type            VARCHAR(30)  NOT NULL,
    quantity                 INTEGER      NOT NULL,
    available_quantity_after INTEGER      NOT NULL,
    reserved_quantity_after  INTEGER      NOT NULL,
    reference                VARCHAR(100),
    note                     VARCHAR(255),
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory_movements PRIMARY KEY (id),
    CONSTRAINT ck_inventory_movements_type
        CHECK (movement_type IN (
                                 'STOCK_IN',
                                 'STOCK_OUT',
                                 'RESERVATION',
                                 'RESERVATION_RELEASE',
                                 'ADJUSTMENT',
                                 'RETURN'
            )),
    CONSTRAINT ck_inventory_movements_quantity_positive
        CHECK (quantity > 0),
    CONSTRAINT ck_inventory_movements_available_after_non_negative
        CHECK (available_quantity_after >= 0),
    CONSTRAINT ck_inventory_movements_reserved_after_non_negative
        CHECK (reserved_quantity_after >= 0),
    CONSTRAINT fk_inventory_movements_inventory_item
        FOREIGN KEY (inventory_item_id)
            REFERENCES inventory_items (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_inventory_movements_item_created_at
    ON inventory_movements (inventory_item_id, created_at DESC);
