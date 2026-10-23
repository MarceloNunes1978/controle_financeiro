-- Schema inicial do controle financeiro pessoal.
-- Valores monetarios sempre NUMERIC(19,2).

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ---------------------------------------------------------------------------
-- Usuarios e autenticacao
-- ---------------------------------------------------------------------------
CREATE TABLE app_user (
    id            UUID PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(180) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_app_user_email UNIQUE (email)
);

CREATE TABLE refresh_token (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash VARCHAR(64)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash)
);
CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);

CREATE TABLE user_settings (
    user_id          UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    alerts_enabled   BOOLEAN      NOT NULL DEFAULT TRUE,
    alert_email      VARCHAR(180),
    alert_thresholds INTEGER[]    NOT NULL DEFAULT '{80,100}'
);

-- ---------------------------------------------------------------------------
-- Contas
-- ---------------------------------------------------------------------------
CREATE TABLE account (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type             VARCHAR(20)  NOT NULL CHECK (type IN ('CHECKING', 'CREDIT_CARD')),
    bank             VARCHAR(20)  NOT NULL CHECK (bank IN ('NUBANK', 'ITAU')),
    nickname         VARCHAR(80)  NOT NULL,
    branch           VARCHAR(10),
    account_number   VARCHAR(20),
    card_last_digits VARCHAR(4),
    closing_day      SMALLINT CHECK (closing_day BETWEEN 1 AND 31),
    due_day          SMALLINT CHECK (due_day BETWEEN 1 AND 31),
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_account_nickname UNIQUE (user_id, nickname)
);
CREATE INDEX idx_account_user ON account (user_id);

-- ---------------------------------------------------------------------------
-- Classificacao
-- ---------------------------------------------------------------------------
CREATE TABLE category (
    id        UUID PRIMARY KEY,
    user_id   UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    parent_id UUID REFERENCES category (id) ON DELETE CASCADE,
    name      VARCHAR(60)  NOT NULL,
    type      VARCHAR(10)  NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
    color     VARCHAR(7)   NOT NULL DEFAULT '#64748B',
    icon      VARCHAR(40)  NOT NULL DEFAULT 'tag'
);
CREATE UNIQUE INDEX uk_category_name
    ON category (user_id, COALESCE(parent_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(name));
CREATE INDEX idx_category_user ON category (user_id);
CREATE INDEX idx_category_parent ON category (parent_id);

CREATE TABLE tag (
    id      UUID PRIMARY KEY,
    user_id UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name    VARCHAR(40) NOT NULL,
    color   VARCHAR(7)  NOT NULL DEFAULT '#0F4C5C'
);
CREATE UNIQUE INDEX uk_tag_name ON tag (user_id, lower(name));

-- ---------------------------------------------------------------------------
-- Importacao
-- ---------------------------------------------------------------------------
CREATE TABLE import_batch (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    account_id       UUID         NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    file_name        VARCHAR(255) NOT NULL,
    format           VARCHAR(10)  NOT NULL CHECK (format IN ('OFX', 'CSV', 'XLS', 'XLSX')),
    status           VARCHAR(12)  NOT NULL CHECK (status IN ('PREVIEW', 'CONFIRMED', 'CANCELLED')),
    invoice_due_date DATE,
    imported_count   INTEGER      NOT NULL DEFAULT 0,
    duplicate_count  INTEGER      NOT NULL DEFAULT 0,
    error_count      INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    confirmed_at     TIMESTAMPTZ
);
CREATE INDEX idx_import_batch_user ON import_batch (user_id, created_at DESC);

CREATE TABLE import_batch_item (
    id                  UUID PRIMARY KEY,
    batch_id            UUID          NOT NULL REFERENCES import_batch (id) ON DELETE CASCADE,
    line_number         INTEGER       NOT NULL,
    transaction_date    DATE,
    competence_date     DATE,
    description         VARCHAR(255),
    original_description VARCHAR(500),
    amount              NUMERIC(19, 2),
    kind                VARCHAR(20) CHECK (kind IN ('EXPENSE', 'INCOME', 'INTERNAL_TRANSFER')),
    category_id         UUID REFERENCES category (id) ON DELETE SET NULL,
    tag_ids             UUID[]        NOT NULL DEFAULT '{}',
    installment_number  SMALLINT,
    installment_total   SMALLINT,
    bank_transaction_id VARCHAR(100),
    dedup_hash          VARCHAR(64),
    duplicate           BOOLEAN       NOT NULL DEFAULT FALSE,
    error_message       VARCHAR(500)
);
CREATE INDEX idx_import_batch_item_batch ON import_batch_item (batch_id, line_number);

-- ---------------------------------------------------------------------------
-- Transacoes
-- ---------------------------------------------------------------------------
CREATE TABLE transaction (
    id                   UUID PRIMARY KEY,
    user_id              UUID           NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    account_id           UUID           NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    import_batch_id      UUID REFERENCES import_batch (id) ON DELETE SET NULL,
    transaction_date     DATE           NOT NULL,
    competence_date      DATE           NOT NULL,
    description          VARCHAR(255)   NOT NULL,
    original_description VARCHAR(500),
    amount               NUMERIC(19, 2) NOT NULL,
    kind                 VARCHAR(20)    NOT NULL CHECK (kind IN ('EXPENSE', 'INCOME', 'INTERNAL_TRANSFER')),
    category_id          UUID REFERENCES category (id) ON DELETE SET NULL,
    installment_number   SMALLINT,
    installment_total    SMALLINT,
    bank_transaction_id  VARCHAR(100),
    dedup_hash           VARCHAR(64),
    transfer_pair_id     UUID REFERENCES transaction (id) ON DELETE SET NULL,
    source               VARCHAR(10)    NOT NULL CHECK (source IN ('IMPORT', 'MANUAL')),
    notes                VARCHAR(500),
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_transaction_dedup UNIQUE (account_id, dedup_hash)
);
CREATE INDEX idx_transaction_user_competence ON transaction (user_id, competence_date);
CREATE INDEX idx_transaction_user_account_competence ON transaction (user_id, account_id, competence_date);
CREATE INDEX idx_transaction_user_category ON transaction (user_id, category_id);
CREATE INDEX idx_transaction_description_trgm ON transaction USING gin (description gin_trgm_ops);

CREATE TABLE transaction_tag (
    transaction_id UUID NOT NULL REFERENCES transaction (id) ON DELETE CASCADE,
    tag_id         UUID NOT NULL REFERENCES tag (id) ON DELETE CASCADE,
    PRIMARY KEY (transaction_id, tag_id)
);
CREATE INDEX idx_transaction_tag_tag ON transaction_tag (tag_id);

-- ---------------------------------------------------------------------------
-- Regras de auto-classificacao
-- ---------------------------------------------------------------------------
CREATE TABLE classification_rule (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    pattern          VARCHAR(200) NOT NULL,
    match_type       VARCHAR(10)  NOT NULL CHECK (match_type IN ('CONTAINS', 'REGEX')),
    account_id       UUID REFERENCES account (id) ON DELETE CASCADE,
    priority         INTEGER      NOT NULL DEFAULT 100,
    category_id      UUID REFERENCES category (id) ON DELETE SET NULL,
    mark_as_transfer BOOLEAN      NOT NULL DEFAULT FALSE,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_rule_user_priority ON classification_rule (user_id, priority);

CREATE TABLE rule_tag (
    rule_id UUID NOT NULL REFERENCES classification_rule (id) ON DELETE CASCADE,
    tag_id  UUID NOT NULL REFERENCES tag (id) ON DELETE CASCADE,
    PRIMARY KEY (rule_id, tag_id)
);

-- ---------------------------------------------------------------------------
-- Orcamentos e alertas
-- ---------------------------------------------------------------------------
CREATE TABLE budget (
    id          UUID PRIMARY KEY,
    user_id     UUID           NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    category_id UUID REFERENCES category (id) ON DELETE CASCADE,
    amount      NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    active      BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_budget_scope
    ON budget (user_id, COALESCE(category_id, '00000000-0000-0000-0000-000000000000'::uuid));

CREATE TABLE budget_alert_log (
    id         UUID PRIMARY KEY,
    budget_id  UUID           NOT NULL REFERENCES budget (id) ON DELETE CASCADE,
    year_month CHAR(7)        NOT NULL,
    threshold  INTEGER        NOT NULL,
    spent      NUMERIC(19, 2) NOT NULL,
    sent_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_budget_alert UNIQUE (budget_id, year_month, threshold)
);
