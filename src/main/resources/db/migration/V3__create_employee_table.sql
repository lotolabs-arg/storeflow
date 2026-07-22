CREATE TABLE employee (
    id               UUID PRIMARY KEY,
    branch_id        UUID            NOT NULL REFERENCES branch (id),
    full_name        VARCHAR(150)    NOT NULL,
    cuil             VARCHAR(20)     NOT NULL,
    email            VARCHAR(255)    NOT NULL UNIQUE,
    password         VARCHAR(255)    NOT NULL,
    telephone_number VARCHAR(30)     NOT NULL,
    active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX idx_employee_branch_id ON employee (branch_id);
