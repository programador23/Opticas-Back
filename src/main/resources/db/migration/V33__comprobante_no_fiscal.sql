-- =====================================================================
-- Interruptor del comprobante de venta no fiscal.
--
-- Cada optica elige con que documento respalda una venta: boleta
-- electronica ante el SII, o comprobante interno sin validez tributaria.
-- Los dos modos son excluyentes: no tiene sentido emitir una boleta y
-- ademas imprimir un comprobante por la misma venta, y el comprobante
-- declararia un monto que el SII ya tiene registrado en la boleta.
--
-- El valor por defecto es TRUE porque una optica que aun no configura el
-- SII igual necesita entregar un respaldo de la venta. Las opticas que ya
-- emiten boletas quedan con el comprobante apagado.
-- =====================================================================

ALTER TABLE datos_tributarios_optica
    ADD COLUMN comprobante_habilitado BOOLEAN NOT NULL DEFAULT TRUE;

-- Quien ya emite boletas electronicas no imprime comprobante: son
-- excluyentes.
UPDATE datos_tributarios_optica
SET comprobante_habilitado = FALSE
WHERE boletas_habilitadas = TRUE;

COMMENT ON COLUMN datos_tributarios_optica.comprobante_habilitado IS
    'La optica imprime comprobante de venta no fiscal. Excluyente con boletas_habilitadas';
