ALTER TABLE sale_payment_method
    DROP COLUMN amount,
    DROP COLUMN percentage_applied_at_sale,
    DROP COLUMN is_surcharge_applied_at_sale;

ALTER TABLE sale
    ADD COLUMN fee_payment_type VARCHAR(20),
    ADD COLUMN fee_percentage   NUMERIC(6, 2),
    ADD COLUMN fee_is_surcharge BOOLEAN,
    ADD COLUMN fee_amount       NUMERIC(14, 2);
