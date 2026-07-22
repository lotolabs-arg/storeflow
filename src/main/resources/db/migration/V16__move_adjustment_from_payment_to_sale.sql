ALTER TABLE sale_payment_method
    DROP COLUMN explicit_adjustment_amount,
    DROP COLUMN explicit_adjustment_description,
    ADD COLUMN base_amount NUMERIC(14, 2) NOT NULL DEFAULT 0;

ALTER TABLE sale_payment_method
    ALTER COLUMN base_amount DROP DEFAULT;

ALTER TABLE sale
    ADD COLUMN adjustment_amount      NUMERIC(14, 2),
    ADD COLUMN adjustment_description VARCHAR(255);
