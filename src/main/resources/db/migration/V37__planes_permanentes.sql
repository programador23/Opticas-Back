-- =====================================================================
-- Planes permanentes.
--
-- Un plan permanente se cobra una sola vez y entrega acceso sin fecha de
-- termino. Se marca en el catalogo (planes.permanente) con su propio precio
-- (planes.precio_permanente_clp); los precios mensual y anual quedan en cero
-- porque no se usan.
--
-- La suscripcion de un plan permanente usa el ciclo PERMANENTE y fin NULL.
-- =====================================================================

ALTER TABLE planes
    ADD COLUMN permanente boolean NOT NULL DEFAULT false,
    ADD COLUMN precio_permanente_clp bigint;

ALTER TABLE planes
    ADD CONSTRAINT planes_precio_permanente_clp_check
        CHECK (precio_permanente_clp IS NULL OR precio_permanente_clp >= 0);

ALTER TABLE planes
    ADD CONSTRAINT ck_planes_permanente_precio
        CHECK (NOT permanente OR precio_permanente_clp IS NOT NULL);

ALTER TABLE suscripciones
    ALTER COLUMN ciclo TYPE varchar(12);

ALTER TABLE pagos_suscripcion
    ALTER COLUMN ciclo TYPE varchar(12);

ALTER TABLE suscripciones
    DROP CONSTRAINT suscripciones_ciclo_check;

ALTER TABLE suscripciones
    ADD CONSTRAINT suscripciones_ciclo_check
        CHECK (ciclo IN ('MENSUAL', 'ANUAL', 'PERMANENTE'));

ALTER TABLE pagos_suscripcion
    DROP CONSTRAINT pagos_suscripcion_ciclo_check;

ALTER TABLE pagos_suscripcion
    ADD CONSTRAINT pagos_suscripcion_ciclo_check
        CHECK (ciclo IN ('MENSUAL', 'ANUAL', 'PERMANENTE'));

ALTER TABLE suscripciones
    ALTER COLUMN fin DROP NOT NULL;

ALTER TABLE suscripciones
    DROP CONSTRAINT ck_suscripciones_rango;

ALTER TABLE suscripciones
    ADD CONSTRAINT ck_suscripciones_rango
        CHECK (fin IS NULL OR fin >= inicio);

ALTER TABLE suscripciones
    ADD CONSTRAINT ck_suscripciones_permanente_sin_fin
        CHECK (ciclo <> 'PERMANENTE' OR fin IS NULL);

COMMENT ON COLUMN planes.permanente IS
    'Plan de pago unico con acceso sin vencimiento';
COMMENT ON COLUMN planes.precio_permanente_clp IS
    'Precio unico del plan permanente. NULL si el plan no es permanente';
COMMENT ON COLUMN suscripciones.fin IS
    'Fin de la suscripcion. NULL en suscripciones de planes permanentes (no vencen)';
