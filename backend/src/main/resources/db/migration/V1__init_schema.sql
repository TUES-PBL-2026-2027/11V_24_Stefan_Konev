CREATE TABLE organizations (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    type          VARCHAR(20)  NOT NULL,
    address       VARCHAR(255) NOT NULL,
    contact_email VARCHAR(150) NOT NULL,
    phone         VARCHAR(30),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT chk_organizations_type
        CHECK (type IN ('SCHOOL', 'UNIVERSITY', 'OTHER'))
);

CREATE TABLE users (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name       VARCHAR(150) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    organization_id BIGINT       NOT NULL REFERENCES organizations(id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,

    CONSTRAINT chk_users_role
        CHECK (role IN ('MEMBER', 'ORG_ADMIN'))
);

-- Enforce at most one ORG_ADMIN per organization (MVP rule)
CREATE UNIQUE INDEX uq_users_one_org_admin_per_org
    ON users (organization_id)
    WHERE role = 'ORG_ADMIN';

CREATE INDEX idx_users_organization_id ON users (organization_id);

CREATE TABLE categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE equipment (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    description     TEXT         NOT NULL,
    model           VARCHAR(100),
    condition       VARCHAR(20)  NOT NULL,
    category_id     BIGINT       NOT NULL REFERENCES categories(id),
    organization_id BIGINT       NOT NULL REFERENCES organizations(id),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_equipment_condition
        CHECK (condition IN ('NEW', 'VERY_GOOD', 'GOOD', 'FAIR')),
    CONSTRAINT chk_equipment_status
        CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_equipment_category_id     ON equipment (category_id);
CREATE INDEX idx_equipment_organization_id ON equipment (organization_id);
CREATE INDEX idx_equipment_status          ON equipment (status);

CREATE TABLE reservations (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equipment_id         BIGINT      NOT NULL REFERENCES equipment(id),
    requested_by_user_id BIGINT      NOT NULL REFERENCES users(id),
    start_date           DATE        NOT NULL,
    end_date             DATE        NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_by_user_id   BIGINT      REFERENCES users(id),
    decided_at           TIMESTAMPTZ,
    request_note         TEXT,

    CONSTRAINT chk_reservations_dates
        CHECK (end_date >= start_date),
    CONSTRAINT chk_reservations_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_reservations_decision_fields
        CHECK (
            (status = 'PENDING' AND decided_by_user_id IS NULL AND decided_at IS NULL)
            OR
            (status IN ('APPROVED', 'REJECTED') AND decided_by_user_id IS NOT NULL AND decided_at IS NOT NULL)
        )
);

CREATE INDEX idx_reservations_equipment_status_dates
    ON reservations (equipment_id, status, start_date, end_date);
CREATE INDEX idx_reservations_requested_by
    ON reservations (requested_by_user_id);
