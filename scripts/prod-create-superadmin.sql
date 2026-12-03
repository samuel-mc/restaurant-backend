-- ==============================================================================
-- Alta única del SUPER_ADMIN en una base de producción nueva.
--
-- En prod el bootstrap automático está desactivado (application-prod.*), así que
-- tras recrear la base no existe ningún SUPER_ADMIN. Este script lo crea una vez.
-- La contraseña nunca se escribe aquí: solo su hash BCrypt.
--
-- 1) Genera el hash en tu máquina (la contraseña se pide sin eco y no queda en
--    el historial del shell):
--
--      python3 -c 'import bcrypt,getpass; print(bcrypt.hashpw(getpass.getpass("Contraseña: ").encode(), bcrypt.gensalt(12)).decode())'
--
-- 2) Ejecuta con psql (comillas simples: el hash contiene '$'):
--
--      psql "$DATABASE_URL" \
--        -v email='tu-correo@dominio.com' \
--        -v hash='$2b$12$...' \
--        -f scripts/prod-create-superadmin.sql
--
--    Si usas el SQL Editor de Neon (no soporta variables de psql), sustituye
--    :'email' y :'hash' por los valores literales entre comillas simples.
--
-- 3) Inicia sesión en /superadmin/login y borra el hash de donde lo hayas pegado.
-- ==============================================================================

\set ON_ERROR_STOP on

BEGIN;

INSERT INTO users (restaurant_id, name, email, password_hash, role, is_active)
VALUES (NULL, 'PlatoListo SuperAdmin', lower(trim(:'email')), :'hash', 'SUPER_ADMIN', true);

-- Debe devolver exactamente una fila
SELECT id, email, role, is_active, created_at
FROM users
WHERE role = 'SUPER_ADMIN';

COMMIT;
