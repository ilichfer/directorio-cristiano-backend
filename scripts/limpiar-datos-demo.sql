-- Limpia las tiendas y cuentas de ejemplo antes de usar el directorio de verdad.
--
-- Qué se considera de ejemplo:
--   * Cuentas: las creadas con el login de demostración (auth_provider = 'google_demo') y las de
--     correos de prueba (@ejemplo.com, @ejemplo.cl, @example.com, @example.cl).
--   * Tiendas: las que no tienen dueño (la siembra de V3 y /api/v1/test/insert-business) y las que
--     pertenecen a una cuenta de ejemplo.
--
-- Al borrar una tienda se borran en cascada sus servicios, valores, testimonios, solicitudes de
-- cambio, solicitudes de servicio e historial de moderación. Los testimonios y solicitudes que una cuenta de ejemplo dejó en una tienda
-- real también se borran, y se recalcula la nota de esa tienda.
--
-- Una cuenta de ejemplo que moderó o editó tiendas reales NO se borra (para no romper su
-- historial): el informe la muestra en "cuentas conservadas" para revisarla a mano.
--
-- Por defecto es un SIMULACRO: muestra qué se borraría y hace ROLLBACK. Para borrar de verdad:
--   psql ... -v aplicar=true -f limpiar-datos-demo.sql
-- (o usa limpiar-datos-demo.ps1, que arma la llamada).

\set ON_ERROR_STOP on
\if :{?aplicar}
\else
  \set aplicar false
\endif

BEGIN;

CREATE TEMP TABLE demo_users ON COMMIT DROP AS
SELECT id, email
FROM users
WHERE auth_provider = 'google_demo'
   OR lower(email) ~ '@(ejemplo|example)\.(com|cl)$';

CREATE TEMP TABLE demo_businesses ON COMMIT DROP AS
SELECT id, name, status
FROM businesses
WHERE owner_id IS NULL
   OR owner_id IN (SELECT id FROM demo_users);

-- Cuentas de ejemplo con actividad sobre tiendas reales: se conservan.
CREATE TEMP TABLE kept_users ON COMMIT DROP AS
SELECT u.id, u.email
FROM demo_users u
WHERE EXISTS (SELECT 1 FROM moderation_events e
              WHERE e.actor_id = u.id
                AND e.business_id NOT IN (SELECT id FROM demo_businesses))
   OR EXISTS (SELECT 1 FROM business_change_requests r
              WHERE (r.submitted_by = u.id OR r.reviewed_by = u.id)
                AND r.business_id NOT IN (SELECT id FROM demo_businesses));

CREATE TEMP TABLE users_to_delete ON COMMIT DROP AS
SELECT id, email FROM demo_users
WHERE id NOT IN (SELECT id FROM kept_users);

-- Tiendas reales con testimonios de cuentas que se van a borrar: hay que recalcular su nota.
CREATE TEMP TABLE rerated_businesses ON COMMIT DROP AS
SELECT DISTINCT r.business_id AS id
FROM reviews r
WHERE r.user_id IN (SELECT id FROM users_to_delete)
  AND r.business_id NOT IN (SELECT id FROM demo_businesses);

\echo
\echo '== Tiendas que se borran'
SELECT name AS tienda, status AS estado FROM demo_businesses ORDER BY name;

\echo '== Cuentas que se borran'
SELECT email FROM users_to_delete ORDER BY email;

\echo '== Cuentas de ejemplo conservadas (tienen actividad en tiendas reales; revisar a mano)'
SELECT email FROM kept_users ORDER BY email;

\echo '== Tiendas reales que pierden testimonios de prueba'
SELECT b.name AS tienda FROM businesses b JOIN rerated_businesses x ON x.id = b.id ORDER BY b.name;

DELETE FROM businesses WHERE id IN (SELECT id FROM demo_businesses);
DELETE FROM reviews WHERE user_id IN (SELECT id FROM users_to_delete);
-- Solicitudes de servicio que las cuentas de ejemplo enviaron a tiendas reales (specs/003). Las
-- enviadas a tiendas de ejemplo ya se borraron en cascada con la tienda.
DELETE FROM service_requests WHERE requester_id IN (SELECT id FROM users_to_delete);

-- Mismo cálculo que BusinessServiceImpl.updateBusinessRating y V6.
UPDATE businesses b
SET rating = COALESCE(
    (SELECT ROUND(AVG(r.rating)::numeric, 1) FROM reviews r WHERE r.business_id = b.id),
    0.0)
WHERE b.id IN (SELECT id FROM rerated_businesses);

DELETE FROM users WHERE id IN (SELECT id FROM users_to_delete);

\echo '== Quedan'
SELECT (SELECT count(*) FROM businesses) AS tiendas,
       (SELECT count(*) FROM users)      AS cuentas;

\if :aplicar
  COMMIT;
  \echo 'Listo: cambios GUARDADOS.'
\else
  ROLLBACK;
  \echo 'SIMULACRO: no se borro nada. Repite con -v aplicar=true (o -Aplicar en el .ps1) para borrar.'
\endif
