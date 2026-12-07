-- =====================================================================
-- Boletas electronicas (DTE tipo 39).
--
-- Cada optica emite con su propio RUT y certificado digital ante el SII.
-- La plataforma solo guarda los datos y orquesta el envio a traves de
-- SimpleAPI: no es emisor, es el sistema de gestion de la optica.
--
-- Los montos se congelan al emitir: un cambio de precio posterior no
-- altera un documento ya timbrado.
-- =====================================================================

-- Datos tributarios del emisor. Una fila por optica.
CREATE TABLE datos_tributarios_optica (
    optica_id            BIGINT PRIMARY KEY REFERENCES opticas(id),
    razon_social         VARCHAR(150) NOT NULL,
    giro_sii             VARCHAR(200) NOT NULL,
    acteco               INTEGER      NOT NULL,
    codigo_sucursal      INTEGER      NOT NULL DEFAULT 1,
    direccion            VARCHAR(250) NOT NULL,
    comuna               VARCHAR(100) NOT NULL,
    -- El SII exige certificar el set de boletas antes de emitir en produccion.
    boletas_certificadas BOOLEAN      NOT NULL DEFAULT FALSE,
    certificado_en       TIMESTAMP,
    actualizada_en       TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Certificado digital del emisor (.pfx). Se guarda cifrado con AES-GCM:
-- el archivo y su clave son credenciales del SII, no datos de negocio.
CREATE TABLE certificados_emisor (
    optica_id       BIGINT PRIMARY KEY REFERENCES opticas(id),
    archivo_cifrado BYTEA        NOT NULL,
    nombre_archivo  VARCHAR(200) NOT NULL,
    clave_cifrada   BYTEA        NOT NULL,
    vence_en        DATE,
    subido_en       TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Folios CAF autorizados por el SII. Uno por tipo de documento y ambiente.
CREATE TABLE folios_caf (
    id            BIGSERIAL PRIMARY KEY,
    optica_id     BIGINT      NOT NULL REFERENCES opticas(id),
    tipo_dte      INTEGER     NOT NULL,
    folio_desde   BIGINT      NOT NULL,
    folio_hasta   BIGINT      NOT NULL,
    folio_actual  BIGINT      NOT NULL,
    xml_caf       BYTEA       NOT NULL,
    ambiente      VARCHAR(20) NOT NULL,
    activo        BOOLEAN     NOT NULL DEFAULT TRUE,
    descargado_en TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_folios_rango CHECK (folio_hasta >= folio_desde),
    CONSTRAINT ck_folios_actual CHECK (folio_actual BETWEEN folio_desde AND folio_hasta),
    CONSTRAINT ck_folios_ambiente CHECK (ambiente IN ('CERTIFICACION', 'PRODUCCION'))
);

CREATE INDEX ix_folios_optica_tipo ON folios_caf (optica_id, tipo_dte, activo);

-- Documentos tributarios emitidos.
CREATE TABLE documentos_tributarios (
    id              BIGSERIAL PRIMARY KEY,
    optica_id       BIGINT       NOT NULL REFERENCES opticas(id),
    orden_id        BIGINT       REFERENCES ordenes(id),
    tipo_dte        INTEGER      NOT NULL,
    folio           BIGINT       NOT NULL,
    estado          VARCHAR(20)  NOT NULL,
    track_id        VARCHAR(100),
    -- Montos congelados al emitir.
    neto_clp        BIGINT       NOT NULL,
    iva_clp         BIGINT       NOT NULL,
    total_clp       BIGINT       NOT NULL,
    -- Datos del receptor al momento de emitir.
    receptor_rut    VARCHAR(20)  NOT NULL,
    receptor_nombre VARCHAR(150) NOT NULL,
    xml_dte         BYTEA,
    pdf_dte         BYTEA,
    respuesta_sii   TEXT,
    emitido_en      TIMESTAMP    NOT NULL DEFAULT NOW(),
    actualizado_en  TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_documentos_estado CHECK (
        estado IN ('PENDIENTE', 'ENVIADO', 'ACEPTADO', 'RECHAZADO', 'ANULADO')),
    CONSTRAINT ux_documentos_folio UNIQUE (optica_id, tipo_dte, folio)
);

CREATE INDEX ix_documentos_optica ON documentos_tributarios (optica_id, emitido_en DESC);
CREATE INDEX ix_documentos_orden ON documentos_tributarios (orden_id);

-- Una orden no puede tener dos boletas vigentes. Se permite reintentar
-- cuando la anterior fue rechazada por el SII.
CREATE UNIQUE INDEX ux_documentos_orden_vigente
    ON documentos_tributarios (orden_id)
    WHERE orden_id IS NOT NULL AND estado <> 'RECHAZADO';
