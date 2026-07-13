ALTER TABLE products
    ADD COLUMN status VARCHAR(20);

UPDATE products
SET status = CASE
                 WHEN active = TRUE THEN 'ACTIVE'
                 ELSE 'DEACTIVATED'
    END;

ALTER TABLE products
    ALTER COLUMN status SET NOT NULL;

ALTER TABLE products
    ADD CONSTRAINT ck_products_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'DEACTIVATED'));

ALTER TABLE products
DROP COLUMN active;