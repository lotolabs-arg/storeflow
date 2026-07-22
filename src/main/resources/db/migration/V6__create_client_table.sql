CREATE TABLE client (
    id                       UUID           PRIMARY KEY,
    branch_id                UUID           NOT NULL REFERENCES branch (id),
    whatsapp_number          VARCHAR(30)    NOT NULL,
    full_name                VARCHAR(150),
    client_dni               VARCHAR(20),
    current_account_amount   NUMERIC(14, 2) NOT NULL DEFAULT 0,
    current_account_limit    NUMERIC(14, 2),
    has_current_account      BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at               TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_client_branch_whatsapp UNIQUE (branch_id, whatsapp_number),
    CONSTRAINT uq_client_branch_dni UNIQUE (branch_id, client_dni)
);

CREATE INDEX idx_client_branch_id ON client (branch_id);
