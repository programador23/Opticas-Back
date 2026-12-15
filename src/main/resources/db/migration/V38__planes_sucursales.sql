-- =====================================================================
-- Sucursales por plan.
--
-- Cada plan indica cuantas sucursales incluye (planes.max_sucursales; NULL
-- significa ilimitadas) y, para planes no permanentes, el precio mensual de
-- cada sucursal adicional (planes.precio_sucursal_extra_clp). El precio extra
-- es informativo: no se suma al checkout ni bloquea la creacion de sucursales.
-- =====================================================================

ALTER TABLE planes
    ADD COLUMN max_sucursales integer,
    ADD COLUMN precio_sucursal_extra_clp bigint;

ALTER TABLE planes
    ADD CONSTRAINT planes_max_sucursales_check
        CHECK (max_sucursales IS NULL OR max_sucursales >= 1);

ALTER TABLE planes
    ADD CONSTRAINT planes_precio_sucursal_extra_clp_check
        CHECK (precio_sucursal_extra_clp IS NULL OR precio_sucursal_extra_clp >= 0);

ALTER TABLE planes
    ADD CONSTRAINT ck_planes_sucursal_extra_precio
        CHECK (precio_sucursal_extra_clp IS NULL OR max_sucursales IS NOT NULL);

ALTER TABLE planes
    ADD CONSTRAINT ck_planes_permanente_sin_sucursal_extra
        CHECK (NOT permanente OR precio_sucursal_extra_clp IS NULL);

COMMENT ON COLUMN planes.max_sucursales IS
    'Sucursales incluidas en el plan. NULL = ilimitadas';
COMMENT ON COLUMN planes.precio_sucursal_extra_clp IS
    'Precio mensual por cada sucursal extra. NULL = sin cobro. Solo planes no permanentes';
