ALTER TABLE branch
    ADD COLUMN allow_negative_stock BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN ticket_footer_text VARCHAR(500);
