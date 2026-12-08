-- Prueba de emision obligatoria antes de habilitar boletas.
--
-- Activar el interruptor ya no basta: la optica debe subir el certificado,
-- cargar folios y emitir una boleta de prueba aceptada por el SII. Solo
-- entonces el sistema considera que puede emitir en produccion.
--
-- Las opticas que ya estaban operando con boletas certificadas se marcan como
-- verificadas para no bloquear una configuracion que ya funcionaba.
ALTER TABLE datos_tributarios_optica
    ADD COLUMN boletas_verificadas BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE datos_tributarios_optica
    ADD COLUMN verificado_en TIMESTAMP;

ALTER TABLE datos_tributarios_optica
    ADD COLUMN prueba_folio BIGINT;

ALTER TABLE datos_tributarios_optica
    ADD COLUMN prueba_estado VARCHAR(20);

ALTER TABLE datos_tributarios_optica
    ADD COLUMN prueba_mensaje VARCHAR(500);

UPDATE datos_tributarios_optica
SET boletas_verificadas = TRUE,
    verificado_en = COALESCE(certificado_en, actualizada_en)
WHERE boletas_certificadas = TRUE AND boletas_habilitadas = TRUE;
