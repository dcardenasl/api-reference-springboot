CREATE TABLE users (
    id            uuid PRIMARY KEY,
    email         varchar(254) NOT NULL,
    name          varchar(100) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role          varchar(10)  NOT NULL CHECK (role IN ('admin', 'user')),
    active        boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX users_email_lower_uq ON users (lower(email));

CREATE TABLE refresh_tokens (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id  uuid        NOT NULL,
    token_hash char(64)    NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX refresh_tokens_token_hash_uq ON refresh_tokens (token_hash);
CREATE INDEX refresh_tokens_user_id_idx ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_id_idx ON refresh_tokens (family_id);

CREATE TABLE categories (
    id          uuid PRIMARY KEY,
    name        varchar(80)  NOT NULL,
    description varchar(500),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX categories_name_lower_uq ON categories (lower(name));

CREATE TABLE products (
    id          uuid PRIMARY KEY,
    sku         varchar(40)  NOT NULL,
    name        varchar(120) NOT NULL,
    description varchar(2000),
    price_cents bigint       NOT NULL CHECK (price_cents BETWEEN 0 AND 100000000),
    category_id uuid         NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    stock       integer      NOT NULL DEFAULT 0 CHECK (stock >= 0),
    active      boolean      NOT NULL DEFAULT true,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX products_sku_lower_uq ON products (lower(sku));
CREATE INDEX products_category_id_idx ON products (category_id);

-- actor_id has no foreign key on purpose: entries survive the deletion of their author.
CREATE TABLE audit_entries (
    id          uuid PRIMARY KEY,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    actor_id    uuid,
    action      varchar(10) NOT NULL CHECK (action IN ('create', 'update', 'delete')),
    entity_type varchar(10) NOT NULL CHECK (entity_type IN ('user', 'category', 'product')),
    entity_id   uuid        NOT NULL,
    changes     jsonb       NOT NULL
);

CREATE INDEX audit_entries_occurred_at_idx ON audit_entries (occurred_at, id);
CREATE INDEX audit_entries_entity_idx ON audit_entries (entity_type, entity_id);
CREATE INDEX audit_entries_actor_id_idx ON audit_entries (actor_id);

CREATE TABLE jobs (
    id                 uuid PRIMARY KEY,
    owner_id           uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type               varchar(20) NOT NULL CHECK (type IN ('products_export')),
    status             varchar(10) NOT NULL CHECK (status IN ('pending', 'running', 'succeeded', 'failed')),
    filter_category_id uuid,
    filter_active      boolean,
    created_at         timestamptz NOT NULL DEFAULT now(),
    started_at         timestamptz,
    finished_at        timestamptz,
    error              text,
    result             text
);

CREATE INDEX jobs_status_created_at_idx ON jobs (status, created_at);
CREATE INDEX jobs_owner_id_idx ON jobs (owner_id);
