-- =====================================================================
-- Configuracion de la optica ("Mi optica").
--
-- Cada optica administra sus propios datos de contacto, marca y
-- preferencias operativas. Los datos legales (RUT, razon social) los
-- sigue administrando el master: cambiarlos altera el contrato.
-- =====================================================================

ALTER TABLE opticas ADD COLUMN IF NOT EXISTS razon_social VARCHAR(200);
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS giro VARCHAR(200);
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS email_contacto VARCHAR(150);
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS sitio_web VARCHAR(200);

-- Direccion de la casa matriz se edita desde "Mi optica"; la columna
-- historica de la optica se mantiene como referencia legal.
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS region VARCHAR(100);

-- Preferencias operativas.
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS pie_documento VARCHAR(300);
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS mensaje_receta VARCHAR(500);
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS dias_alerta_stock INTEGER NOT NULL DEFAULT 30;
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS hora_apertura VARCHAR(5) NOT NULL DEFAULT '09:00';
ALTER TABLE opticas ADD COLUMN IF NOT EXISTS hora_cierre VARCHAR(5) NOT NULL DEFAULT '19:00';

-- La razon social arranca con el nombre: es lo que se imprime en documentos
-- hasta que el administrador la complete.
UPDATE opticas SET razon_social = nombre WHERE razon_social IS NULL;

ALTER TABLE opticas ADD CONSTRAINT ck_opticas_dias_alerta
    CHECK (dias_alerta_stock BETWEEN 1 AND 365);
