-- =====================================================================
-- Venta a consumidor final sin cliente registrado.
--
-- Los lentes de sol y accesorios se venden sin receta y, a menudo, sin
-- identificar al comprador. La orden deja de exigir cliente: cuando
-- cliente_id es NULL la venta es a consumidor final y la boleta se emite
-- con el RUT generico 66666666-6.
--
-- Las ventas con armazon o cristales siguen exigiendo cliente y receta;
-- esa regla la valida el servicio de ordenes.
-- =====================================================================

ALTER TABLE ordenes
    ALTER COLUMN cliente_id DROP NOT NULL;

COMMENT ON COLUMN ordenes.cliente_id IS
    'Cliente de la orden. NULL = venta a consumidor final (lentes de sol, accesorios o servicios sin receta)';
