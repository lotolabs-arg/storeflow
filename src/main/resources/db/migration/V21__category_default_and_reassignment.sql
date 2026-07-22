-- Adds a per-branch "default" Category ("Sin etiqueta") that Products fall
-- back to when their real Category is disabled — see CategoryService for the
-- reassignment logic. is_default is never true for more than one row per
-- branch, enforced at the application layer (there is exactly one seeded per
-- Branch, and it can never be created/deleted manually).
ALTER TABLE category ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT FALSE;

-- Seed a "Sin etiqueta" default Category for every existing Branch that
-- doesn't have one yet (fresh installs get theirs from BranchService#create
-- going forward; this backfills branches created before this migration).
INSERT INTO category (id, branch_id, name, active, is_default, created_at)
SELECT gen_random_uuid(), b.id, 'Sin etiqueta', TRUE, TRUE, now()
FROM branch b
WHERE NOT EXISTS (
    SELECT 1 FROM category c WHERE c.branch_id = b.id AND c.is_default = TRUE
);
