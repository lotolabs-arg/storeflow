CREATE TABLE sale_item (
    id                 UUID           PRIMARY KEY,
    sale_id            UUID           NOT NULL REFERENCES sale (id),
    product_id         UUID           NOT NULL REFERENCES product (id),
    quantity           NUMERIC(14, 3) NOT NULL,
    unit_price_at_sale NUMERIC(14, 2) NOT NULL,
    subtotal           NUMERIC(14, 2) NOT NULL
);

CREATE INDEX idx_sale_item_sale_id ON sale_item (sale_id);
CREATE INDEX idx_sale_item_product_id ON sale_item (product_id);
