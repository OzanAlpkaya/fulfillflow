CREATE TABLE inventory_reservations
(
    id          UUID        NOT NULL,
    order_id    UUID        NOT NULL,
    status      VARCHAR(20) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    released_at TIMESTAMPTZ,
    version     BIGINT      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory_reservations PRIMARY KEY (id),
    CONSTRAINT ck_inventory_reservations_status
        CHECK (status IN ('ACTIVE', 'CONFIRMED', 'RELEASED', 'EXPIRED')),
    CONSTRAINT fk_inventory_reservations_order
        FOREIGN KEY (order_id)
            REFERENCES orders (id)
            ON DELETE RESTRICT
);

-- An order may hold at most one ACTIVE reservation at a time. Enforced here
-- rather than only in the service, so a race cannot double-reserve an order.
-- Released, confirmed and expired rows stay as history and are not constrained.
CREATE UNIQUE INDEX uk_inventory_reservations_one_active_per_order
    ON inventory_reservations (order_id)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_inventory_reservations_status_expires_at
    ON inventory_reservations (status, expires_at);

CREATE TABLE inventory_reservation_items
(
    id                 UUID        NOT NULL,
    reservation_id     UUID        NOT NULL,
    inventory_item_id  UUID        NOT NULL,
    product_variant_id UUID        NOT NULL,
    warehouse_id       UUID        NOT NULL,
    quantity           INTEGER     NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory_reservation_items PRIMARY KEY (id),
    CONSTRAINT uk_inventory_reservation_items_reservation_item
        UNIQUE (reservation_id, inventory_item_id),
    CONSTRAINT ck_inventory_reservation_items_quantity_positive
        CHECK (quantity > 0),
    CONSTRAINT fk_inventory_reservation_items_reservation
        FOREIGN KEY (reservation_id)
            REFERENCES inventory_reservations (id)
            ON DELETE CASCADE,
    CONSTRAINT fk_inventory_reservation_items_inventory_item
        FOREIGN KEY (inventory_item_id)
            REFERENCES inventory_items (id)
            ON DELETE RESTRICT
);

CREATE INDEX idx_inventory_reservation_items_reservation_id
    ON inventory_reservation_items (reservation_id);
