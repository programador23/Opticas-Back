-- Precios de oferta por plan. Nulo significa que el plan no tiene oferta.
-- El precio de lista (precio_mensual_clp / precio_anual_clp) no se modifica:
-- la oferta es un descuento encima y se aplica al activar una suscripcion.

ALTER TABLE planes ADD COLUMN oferta_mensual_clp BIGINT
    CHECK (oferta_mensual_clp IS NULL OR oferta_mensual_clp >= 0);

ALTER TABLE planes ADD COLUMN oferta_anual_clp BIGINT
    CHECK (oferta_anual_clp IS NULL OR oferta_anual_clp >= 0);

-- Nulo con oferta cargada significa oferta permanente.
ALTER TABLE planes ADD COLUMN oferta_hasta DATE;
