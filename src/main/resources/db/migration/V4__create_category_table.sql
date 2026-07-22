CREATE TABLE category (
    id         UUID PRIMARY KEY,
    branch_id  UUID         NOT NULL REFERENCES branch (id),
    name       VARCHAR(150) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_category_branch_name UNIQUE (branch_id, name)
);

CREATE INDEX idx_category_branch_id ON category (branch_id);
