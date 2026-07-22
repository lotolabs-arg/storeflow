-- Records a payment made by a Client against their running-tab
-- (cuenta corriente) balance, distinct from a Sale (no products involved).
CREATE TABLE client_account_payment (
    id                      UUID           PRIMARY KEY,
    branch_id               UUID           NOT NULL REFERENCES branch (id),
    client_id               UUID           NOT NULL REFERENCES client (id),
    amount                  NUMERIC(14, 2) NOT NULL,
    branch_payment_method_id UUID          NOT NULL REFERENCES branch_payment_method (id),
    reference_name          VARCHAR(255),
    paid_by                 UUID           NOT NULL,
    paid_at                 TIMESTAMPTZ    NOT NULL
);

CREATE INDEX idx_client_account_payment_branch_id ON client_account_payment (branch_id);
CREATE INDEX idx_client_account_payment_client_id ON client_account_payment (client_id);
