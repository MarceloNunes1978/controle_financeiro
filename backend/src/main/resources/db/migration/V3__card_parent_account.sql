-- Cartoes de credito vinculados a conta corrente do banco em que foram emitidos.
-- Cartoes antigos (sem vinculo) continuam validos: a coluna e opcional.
ALTER TABLE account
    ADD COLUMN parent_account_id UUID REFERENCES account (id) ON DELETE RESTRICT;

ALTER TABLE account
    ADD CONSTRAINT ck_account_parent_is_card
        CHECK (parent_account_id IS NULL OR type = 'CREDIT_CARD');

CREATE INDEX idx_account_parent ON account (parent_account_id);
