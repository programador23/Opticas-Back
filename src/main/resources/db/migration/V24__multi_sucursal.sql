-- Multi-sucursal: una optica (tenant) puede tener varias sucursales fisicas.
--
-- Modelo:
--   opticas    = la empresa (tenant). Es la que paga la suscripcion.
--   sucursales = los locales fisicos. Cada uno con su direccion, su stock y su caja.
--
-- Las tablas que dependen de la ubicacion fisica (productos, ordenes, citas,
-- correlativos) pasan a apuntar a la sucursal. Las que son de la empresa
-- (usuarios, clientes, recetas, suscripciones) siguen apuntando a la optica.
--
-- Compatibilidad: cada optica existente recibe una sucursal "Casa matriz" con
-- sus datos actuales, y todas las filas existentes se reasignan a ella. Nada
-- se pierde y el codigo actual sigue funcionando.

CREATE TABLE IF NOT EXISTS sucursales (
    id             BIGSERIAL PRIMARY KEY,
    optica_id      BIGINT       NOT NULL REFERENCES opticas(id),
    nombre         VARCHAR(120) NOT NULL,
    direccion      VARCHAR(250) NOT NULL,
    comuna         VARCHAR(100) NOT NULL,
    telefono       VARCHAR(30),
    -- La casa matriz es la sucursal que se crea con la optica. No se puede
    -- borrar: es la que hereda los datos historicos.
    es_matriz      BOOLEAN      NOT NULL DEFAULT FALSE,
    activa         BOOLEAN      NOT NULL DEFAULT TRUE,
    creada_en      TIMESTAMP    NOT NULL DEFAULT NOW(),
    actualizada_en TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS ix_sucursales_optica ON sucursales (optica_id);

-- Una sola matriz por optica.
CREATE UNIQUE INDEX IF NOT EXISTS ux_sucursales_matriz ON sucursales (optica_id)
    WHERE es_matriz;

-- 1. Crear la casa matriz de cada optica que aun no la tenga.
INSERT INTO sucursales (optica_id, nombre, direccion, comuna, telefono, es_matriz)
SELECT o.id, o.nombre, o.direccion, o.comuna, o.telefono, TRUE
FROM opticas o
WHERE NOT EXISTS (
    SELECT 1 FROM sucursales s WHERE s.optica_id = o.id AND s.es_matriz
);

-- 2. Agregar sucursal_id a las tablas que dependen de la ubicacion fisica.
ALTER TABLE productos    ADD COLUMN IF NOT EXISTS sucursal_id BIGINT REFERENCES sucursales(id);
ALTER TABLE ordenes      ADD COLUMN IF NOT EXISTS sucursal_id BIGINT REFERENCES sucursales(id);
ALTER TABLE citas        ADD COLUMN IF NOT EXISTS sucursal_id BIGINT REFERENCES sucursales(id);
ALTER TABLE correlativos ADD COLUMN IF NOT EXISTS sucursal_id BIGINT REFERENCES sucursales(id);

-- El usuario puede quedar asignado a una sucursal. Nulo = casa matriz.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS sucursal_id BIGINT REFERENCES sucursales(id);

-- 3. Reasignar las filas existentes a la matriz de su optica.
UPDATE productos p
   SET sucursal_id = s.id
  FROM sucursales s
 WHERE s.optica_id = p.optica_id AND s.es_matriz;

UPDATE ordenes o
   SET sucursal_id = s.id
  FROM sucursales s
 WHERE s.optica_id = o.optica_id AND s.es_matriz;

UPDATE citas c
   SET sucursal_id = s.id
  FROM sucursales s
 WHERE s.optica_id = c.optica_id AND s.es_matriz;

UPDATE correlativos c
   SET sucursal_id = s.id
  FROM sucursales s
 WHERE s.optica_id = c.optica_id AND s.es_matriz;

-- 4. Ahora que todas las filas tienen sucursal, la columna es obligatoria.
ALTER TABLE productos    ALTER COLUMN sucursal_id SET NOT NULL;
ALTER TABLE ordenes      ALTER COLUMN sucursal_id SET NOT NULL;
ALTER TABLE citas        ALTER COLUMN sucursal_id SET NOT NULL;
ALTER TABLE correlativos ALTER COLUMN sucursal_id SET NOT NULL;

-- 5. Indices para las consultas por sucursal.
CREATE INDEX IF NOT EXISTS ix_productos_sucursal ON productos (sucursal_id);
CREATE INDEX IF NOT EXISTS ix_ordenes_sucursal ON ordenes (sucursal_id);
CREATE INDEX IF NOT EXISTS ix_citas_sucursal ON citas (sucursal_id);

-- 6. El correlativo pasa a ser por sucursal: dos sucursales pueden emitir
--    folios independientes sin chocar. La PK actual es (optica_id, tipo).
ALTER TABLE correlativos DROP CONSTRAINT IF EXISTS correlativos_pkey;
ALTER TABLE correlativos ADD PRIMARY KEY (sucursal_id, tipo);

-- optica_id deja de ser obligatorio: la sucursal ya identifica la optica.
ALTER TABLE correlativos ALTER COLUMN optica_id DROP NOT NULL;

-- 7. El SKU es unico por sucursal, no por optica: dos locales pueden tener el
--    mismo armazon con el mismo SKU en su propio stock.
DROP INDEX IF EXISTS ux_productos_optica_sku;
CREATE UNIQUE INDEX IF NOT EXISTS ux_productos_sucursal_sku ON productos (sucursal_id, sku)
    WHERE sku IS NOT NULL;

COMMENT ON TABLE sucursales IS
    'Locales fisicos de una optica. La matriz se crea con la optica y hereda los datos historicos.';
COMMENT ON COLUMN sucursales.es_matriz IS
    'Casa matriz. No se puede eliminar: es la que recibe los datos al crear la optica.';
COMMENT ON COLUMN productos.sucursal_id IS
    'Local donde esta el stock. El stock es por sucursal, no por optica.';
COMMENT ON COLUMN correlativos.sucursal_id IS
    'Los folios son por sucursal: cada local lleva su propia numeracion.';
