-- =====================================================================
-- El comprobante no fiscal queda desactivado por defecto en cuentas nuevas.
--
-- Una optica recien creada no imprime ningun documento hasta que el dueno
-- active explicitamente la boleta electronica o el comprobante no fiscal.
-- Las opticas existentes conservan su configuracion actual.
-- =====================================================================

ALTER TABLE datos_tributarios_optica
    ALTER COLUMN comprobante_habilitado SET DEFAULT FALSE;

COMMENT ON COLUMN datos_tributarios_optica.comprobante_habilitado IS
    'La optica imprime comprobante de venta no fiscal. Desactivado por defecto en cuentas nuevas';
