-- =====================================================================
-- Sobre de envio (EnvioBOLETA) del documento tributario.
--
-- El SII no recibe DTE sueltos: recibe un sobre con una caratula que
-- identifica al emisor y el set de documentos, firmado aparte del DTE.
-- SimpleAPI lo entrega en el paso envio/generar y hoy se descartaba.
--
-- Se guarda por dos motivos:
--   1. La representacion impresa (PDF 80 mm) se genera desde el sobre, no
--      desde el DTE: sin el, la descarga del PDF falla.
--   2. Es la constancia exacta de lo que se envio al SII.
--
-- Los documentos emitidos antes de esta migracion quedan en NULL: su PDF
-- no se puede regenerar sin volver a llamar a SimpleAPI.
-- =====================================================================

ALTER TABLE documentos_tributarios
    ADD COLUMN xml_sobre BYTEA;

COMMENT ON COLUMN documentos_tributarios.xml_sobre IS
    'Sobre EnvioBOLETA firmado, tal como se envio al SII';