ALTER TABLE sale_payment_method
    ADD COLUMN explicit_adjustment_amount      NUMERIC(14, 2),
    ADD COLUMN explicit_adjustment_description VARCHAR(255);
