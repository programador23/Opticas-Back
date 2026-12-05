-- Anclaje de la firma de la ficha clinica en el registro append-only.
--
-- La firma simple guarda el hash en la propia fila de la atencion, pero quien
-- tenga acceso de escritura podria alterar el contenido y recalcular el hash.
-- Al dejar una copia del hash en auditoria_acceso, que no admite UPDATE ni
-- DELETE, el valor original queda como evidencia independiente.

ALTER TABLE auditoria_acceso ADD COLUMN hash_evidencia VARCHAR(64);

COMMENT ON COLUMN auditoria_acceso.hash_evidencia IS
    'SHA-256 del documento firmado. Copia anclada fuera de la fila original.';
