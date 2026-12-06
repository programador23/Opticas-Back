-- =====================================================================
-- Vencimiento de la cotizacion.
--
-- Una cotizacion es una oferta de precio, no una venta: si el cliente no
-- vuelve, no debe quedar en el tablero para siempre con precios viejos.
-- Vence a las 24 horas y se elimina automaticamente.
-- =====================================================================

-- Indice para el barrido de cotizaciones vencidas: busca por estado y fecha.
CREATE INDEX IF NOT EXISTS ix_ordenes_cotizacion_vencida
    ON ordenes(creado_en) WHERE estado = 'COTIZACION';
