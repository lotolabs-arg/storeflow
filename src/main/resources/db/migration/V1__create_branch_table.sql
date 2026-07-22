CREATE TABLE branch (
    id              UUID PRIMARY KEY,
    owner_cuil      VARCHAR(20)     NOT NULL,
    branch_name     VARCHAR(150)    NOT NULL,
    fiscal_address  VARCHAR(255)    NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT now(),
    version         BIGINT          NOT NULL DEFAULT 0,

    CONSTRAINT uk_branch_owner_cuil_fiscal_address UNIQUE (owner_cuil, fiscal_address)
);

CREATE INDEX idx_branch_owner_cuil ON branch (owner_cuil);
