-- Turns cash_closing from a "one row per day" upsert model into an
-- immutable append-only history: every time the register is (re)closed for a
-- day, a new row is inserted, and all prior closings for that same day are
-- preserved rather than overwritten.
ALTER TABLE cash_closing DROP CONSTRAINT uq_cash_closing_branch_date;

CREATE INDEX idx_cash_closing_branch_date ON cash_closing (branch_id, closing_date);
