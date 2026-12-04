-- Firma electronica simple de la ficha clinica.
--
-- Ley 19.799 sobre documentos electronicos: la firma electronica simple es
-- cualquier dato electronico que permite identificar al firmante y detectar
-- cambios posteriores en el documento. Aqui se cumple con:
--   * hash_sha256: SHA-256 del contenido clinico canonico
--   * firmado_en: sello de tiempo del momento de la firma
--   * firmado_por: usuario que registro la atencion
--
-- No reemplaza una firma electronica avanzada (certificado de entidad
-- acreditada), pero da trazabilidad e integridad verificable.

ALTER TABLE atenciones_clinicas ADD COLUMN hash_sha256 VARCHAR(64);
ALTER TABLE atenciones_clinicas ADD COLUMN firmado_en TIMESTAMPTZ;
ALTER TABLE atenciones_clinicas ADD COLUMN firmado_por BIGINT REFERENCES usuarios(id);

-- Una ficha firmada no puede modificarse: el hash dejaria de coincidir.
CREATE OR REPLACE FUNCTION atencion_firmada_inmutable() RETURNS trigger AS $$
BEGIN
    IF OLD.hash_sha256 IS NOT NULL THEN
        RAISE EXCEPTION 'La ficha clinica ya fue firmada y no puede modificarse';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_atencion_firmada_inmutable
    BEFORE UPDATE ON atenciones_clinicas
    FOR EACH ROW EXECUTE FUNCTION atencion_firmada_inmutable();
