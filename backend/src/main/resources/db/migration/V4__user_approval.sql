-- Novos cadastros so entram depois da aprovacao de um administrador.
-- Usuarios ja existentes continuam com acesso (APPROVED); os novos nascem PENDING.
ALTER TABLE app_user
    ADD COLUMN status      VARCHAR(16) NOT NULL DEFAULT 'APPROVED',
    ADD COLUMN role        VARCHAR(16) NOT NULL DEFAULT 'USER',
    ADD COLUMN reviewed_at TIMESTAMPTZ;

ALTER TABLE app_user ALTER COLUMN status SET DEFAULT 'PENDING';

ALTER TABLE app_user
    ADD CONSTRAINT ck_app_user_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD CONSTRAINT ck_app_user_role CHECK (role IN ('USER', 'ADMIN'));
