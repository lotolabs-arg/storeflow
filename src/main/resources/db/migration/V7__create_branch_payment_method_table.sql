CREATE TABLE branch_payment_method (
    id           UUID           PRIMARY KEY,
    branch_id    UUID           NOT NULL REFERENCES branch (id),
    payment_type VARCHAR(20)    NOT NULL,
    percentage   NUMERIC(6, 2)  NOT NULL DEFAULT 0,
    is_surcharge BOOLEAN        NOT NULL DEFAULT FALSE,
    active       BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_branch_payment_method_branch_type UNIQUE (branch_id, payment_type)
);

CREATE INDEX idx_branch_payment_method_branch_id ON branch_payment_method (branch_id);
