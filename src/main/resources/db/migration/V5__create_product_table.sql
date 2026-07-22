CREATE TABLE product (
    id                        UUID           PRIMARY KEY,
    branch_id                 UUID           NOT NULL REFERENCES branch (id),
    category_id               UUID           NOT NULL REFERENCES category (id),
    barcode                   VARCHAR(64),
    name                      VARCHAR(150)   NOT NULL,
    cost                      NUMERIC(14, 2) NOT NULL,
    profit_margin_percentage  NUMERIC(6, 2)  NOT NULL,
    sale_price                NUMERIC(14, 2) NOT NULL,
    in_stock                  NUMERIC(14, 3) NOT NULL DEFAULT 0,
    fractionable              BOOLEAN        NOT NULL DEFAULT FALSE,
    unit_type                 VARCHAR(20)    NOT NULL,
    active                    BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT now(),
    version                   BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_product_branch_barcode UNIQUE (branch_id, barcode)
);

CREATE INDEX idx_product_branch_id ON product (branch_id);
CREATE INDEX idx_product_category_id ON product (category_id);
