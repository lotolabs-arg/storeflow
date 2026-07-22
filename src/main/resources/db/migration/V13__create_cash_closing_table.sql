CREATE TABLE cash_closing (
    id                   UUID           PRIMARY KEY,
    branch_id            UUID           NOT NULL REFERENCES branch (id),
    closing_date         DATE           NOT NULL,
    counted_cash_amount  NUMERIC(14, 2) NOT NULL,
    expected_cash_amount NUMERIC(14, 2) NOT NULL,
    difference           NUMERIC(14, 2) NOT NULL,
    notes                VARCHAR(255),
    closed_by            UUID,
    closed_at            TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_cash_closing_branch_date UNIQUE (branch_id, closing_date)
);

CREATE INDEX idx_cash_closing_branch_id ON cash_closing (branch_id);
