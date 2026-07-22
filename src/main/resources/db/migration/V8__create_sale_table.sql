CREATE TABLE sale (
    id                               UUID           PRIMARY KEY,
    branch_id                        UUID           NOT NULL REFERENCES branch (id),
    seller_type                      VARCHAR(20)    NOT NULL,
    seller_id                        UUID           NOT NULL,
    client_id                        UUID REFERENCES client (id),
    amount                           NUMERIC(14, 2) NOT NULL,
    general_adjustment_percentage    NUMERIC(6, 2),
    is_general_adjustment_surcharge  BOOLEAN,
    general_adjustment_description   VARCHAR(255),
    fiscally_invoiced                BOOLEAN        NOT NULL DEFAULT FALSE,
    sale_date                        TIMESTAMPTZ    NOT NULL,
    status                           VARCHAR(20)    NOT NULL,
    cancelled_by                     UUID
);

CREATE INDEX idx_sale_branch_id ON sale (branch_id);
CREATE INDEX idx_sale_client_id ON sale (client_id);
CREATE INDEX idx_sale_seller_id ON sale (seller_id);
