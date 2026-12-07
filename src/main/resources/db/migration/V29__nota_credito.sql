-- =====================================================================
-- Nota de credito electronica (DTE tipo 61).
--
-- Anula total o parcialmente una boleta ya aceptada por el SII. El
-- documento de referencia es obligatorio: una nota de credito sin boleta
-- original no tiene sentido tributario.
-- =====================================================================

-- Folio y tipo del documento que esta nota anula.
ALTER TABLE documentos_tributarios
    ADD COLUMN IF NOT EXISTS referencia_tipo_dte INTEGER,
    ADD COLUMN IF NOT EXISTS referencia_folio    BIGINT,
    ADD COLUMN IF NOT EXISTS motivo_anulacion    VARCHAR(200);

-- Una nota de credito siempre apunta a un documento anterior.
ALTER TABLE documentos_tributarios
    ADD CONSTRAINT ck_documentos_referencia CHECK (
        tipo_dte <> 61
        OR (referencia_tipo_dte IS NOT NULL AND referencia_folio IS NOT NULL));

-- Una boleta solo se puede anular una vez: dos notas de credito vigentes
-- sobre el mismo folio duplicarian la devolucion.
CREATE UNIQUE INDEX ux_notas_credito_vigente
    ON documentos_tributarios (optica_id, referencia_tipo_dte, referencia_folio)
    WHERE tipo_dte = 61 AND estado <> 'RECHAZADO';
