-- V1003__revoked_jwt_tokens.sql
-- Denylist persistente de JWT (logout / revocación). Sobrevive a reinicios y a los
-- apagados por inactividad de Render: sin esto, un token cerrado con logout volvía
-- a ser válido tras cada reinicio hasta su expiración natural.
-- Una fila por logout; se purgan las vencidas. No es tabla multi-tenant.

CREATE TABLE IF NOT EXISTS revoked_jwt_tokens (
    jti         VARCHAR(64)              PRIMARY KEY,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_revoked_jwt_tokens_expires_at
    ON revoked_jwt_tokens (expires_at);
