ALTER TABLE product_variants
ALTER COLUMN currency TYPE VARCHAR(3)
    USING TRIM(currency);