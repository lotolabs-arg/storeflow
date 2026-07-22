CREATE TABLE sale_payment_method (
    id                            UUID           PRIMARY KEY,
    sale_id                       UUID           NOT NULL REFERENCES sale (id),
    branch_payment_method_id      UUID           NOT NULL REFERENCES branch_payment_method (id),
    amount                        NUMERIC(14, 2) NOT NULL,
    percentage_applied_at_sale    NUMERIC(6, 2)  NOT NULL,
    is_surcharge_applied_at_sale  BOOLEAN        NOT NULL,
    reference_name                VARCHAR(150)
);

CREATE INDEX idx_sale_payment_method_sale_id ON sale_payment_method (sale_id);
