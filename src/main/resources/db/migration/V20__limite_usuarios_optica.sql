-- Limite de usuarios por optica.
--
-- El plan contratado define cuantos usuarios puede tener la optica. Mientras
-- la rama de medios de pago (V9-V13) no este fusionada, el limite vive aqui y
-- el plan lo sobrescribe cuando se active la suscripcion.
--
-- NULL = ilimitado. Por defecto 3: un administrador y dos profesionales con
-- acceso al sistema, que es el caso tipico de una optica de barrio.

ALTER TABLE opticas ADD COLUMN max_usuarios INTEGER;

ALTER TABLE opticas ADD CONSTRAINT ck_opticas_max_usuarios
    CHECK (max_usuarios IS NULL OR max_usuarios > 0);

UPDATE opticas SET max_usuarios = 3 WHERE max_usuarios IS NULL;

COMMENT ON COLUMN opticas.max_usuarios IS
    'Tope de usuarios activos. NULL = ilimitado. Lo fija el plan contratado.';
