-- =====================================================================
-- Esquema inicial: SaaS multi-optica para opticas en Chile
-- Montos monetarios en pesos chilenos enteros (BIGINT) para evitar
-- errores de punto flotante.
-- =====================================================================

-- 1. Opticas (tenants) y usuarios -------------------------------------
CREATE TABLE opticas (
    id            BIGSERIAL PRIMARY KEY,
    nombre        VARCHAR(150) NOT NULL,
    rut_empresa   VARCHAR(20)  NOT NULL,
    direccion     VARCHAR(250) NOT NULL,
    comuna        VARCHAR(100) NOT NULL,
    telefono      VARCHAR(30),
    activa        BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en     TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE usuarios (
    id             BIGSERIAL PRIMARY KEY,
    optica_id      BIGINT       NOT NULL REFERENCES opticas(id),
    nombre         VARCHAR(120) NOT NULL,
    email          VARCHAR(150) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    rol            VARCHAR(30)  NOT NULL,
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('ADMIN_OPTICA', 'VENDEDOR'))
);
CREATE INDEX ix_usuarios_optica ON usuarios(optica_id);

-- 2. Correlativos por optica (folios MINSAL y numero de orden) --------
-- Se leen con SELECT ... FOR UPDATE para garantizar correlatividad
-- estricta sin saltos ni colisiones bajo concurrencia.
CREATE TABLE correlativos (
    optica_id    BIGINT      NOT NULL REFERENCES opticas(id),
    tipo         VARCHAR(30) NOT NULL,
    ultimo_folio BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (optica_id, tipo),
    CONSTRAINT ck_correlativos_tipo CHECK (tipo IN ('FOLIO_LIBRO', 'NUMERO_ORDEN'))
);

-- 3. Clientes ---------------------------------------------------------
CREATE TABLE clientes (
    id                BIGSERIAL PRIMARY KEY,
    optica_id         BIGINT       NOT NULL REFERENCES opticas(id),
    rut               VARCHAR(20)  NOT NULL,
    nombre_completo   VARCHAR(150) NOT NULL,
    telefono_whatsapp VARCHAR(30),
    email             VARCHAR(150),
    notas             TEXT,
    creado_en         TIMESTAMP    NOT NULL DEFAULT NOW(),
    UNIQUE (optica_id, rut)
);
CREATE INDEX ix_clientes_optica_nombre ON clientes(optica_id, nombre_completo);

-- 4. Libro de Recetas (Normativa MINSAL D.S. N 4 de 1985) -------------
-- folio_libro es NULL mientras la receta esta en BORRADOR (cotizacion).
-- Al confirmar la venta se asigna el folio correlativo y pasa a VIGENTE.
CREATE TABLE recetas (
    id                 BIGSERIAL PRIMARY KEY,
    optica_id          BIGINT       NOT NULL REFERENCES opticas(id),
    folio_libro        BIGINT,
    cliente_id         BIGINT       NOT NULL REFERENCES clientes(id),
    fecha_emision      DATE         NOT NULL,
    fecha_despacho     DATE         NOT NULL DEFAULT CURRENT_DATE,
    profesional_nombre VARCHAR(150) NOT NULL,
    profesional_rut    VARCHAR(20),
    tipo_uso           VARCHAR(40)  NOT NULL,
    od_esfera          NUMERIC(5,2),
    od_cilindro        NUMERIC(5,2),
    od_eje             INTEGER,
    od_adicion         NUMERIC(5,2),
    od_dp              NUMERIC(4,1),
    od_altura          NUMERIC(4,1),
    oi_esfera          NUMERIC(5,2),
    oi_cilindro        NUMERIC(5,2),
    oi_eje             INTEGER,
    oi_adicion         NUMERIC(5,2),
    oi_dp              NUMERIC(4,1),
    oi_altura          NUMERIC(4,1),
    estado             VARCHAR(20)  NOT NULL DEFAULT 'BORRADOR',
    motivo_anulacion   TEXT,
    anulada_en         TIMESTAMP,
    anulada_por        BIGINT REFERENCES usuarios(id),
    creado_en          TIMESTAMP    NOT NULL DEFAULT NOW(),
    UNIQUE (optica_id, folio_libro),
    CONSTRAINT ck_recetas_estado CHECK (estado IN ('BORRADOR', 'VIGENTE', 'ANULADA')),
    CONSTRAINT ck_recetas_tipo_uso CHECK (tipo_uso IN ('LEJOS', 'CERCA', 'BIFOCAL', 'MULTIFOCAL', 'CONTACTO')),
    CONSTRAINT ck_recetas_folio_vigente CHECK (estado = 'BORRADOR' OR folio_libro IS NOT NULL)
);
CREATE INDEX ix_recetas_optica_folio ON recetas(optica_id, folio_libro DESC);
CREATE INDEX ix_recetas_cliente ON recetas(cliente_id);

-- 5. Productos (armazones, cristales en stock, accesorios) ------------
CREATE TABLE productos (
    id               BIGSERIAL PRIMARY KEY,
    optica_id        BIGINT       NOT NULL REFERENCES opticas(id),
    sku              VARCHAR(60),
    tipo             VARCHAR(30)  NOT NULL,
    marca            VARCHAR(100),
    modelo           VARCHAR(120),
    color            VARCHAR(60),
    material         VARCHAR(60),
    tipo_cristal     VARCHAR(40),
    tratamientos     VARCHAR(200),
    precio_venta_clp BIGINT       NOT NULL DEFAULT 0,
    costo_clp        BIGINT       NOT NULL DEFAULT 0,
    stock_actual     INTEGER      NOT NULL DEFAULT 0,
    stock_minimo     INTEGER      NOT NULL DEFAULT 0,
    activo           BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en        TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_productos_tipo CHECK (tipo IN ('ARMAZON', 'CRISTAL_STOCK', 'ACCESORIO')),
    CONSTRAINT ck_productos_tipo_cristal CHECK (tipo_cristal IS NULL OR tipo_cristal IN ('MONOFOCAL', 'BIFOCAL', 'MULTIFOCAL', 'CONTACTO')),
    CONSTRAINT ck_productos_stock CHECK (stock_actual >= 0)
);
CREATE INDEX ix_productos_optica_tipo ON productos(optica_id, tipo);
CREATE UNIQUE INDEX ux_productos_optica_sku ON productos(optica_id, sku) WHERE sku IS NOT NULL;

-- 6. Ordenes de trabajo ----------------------------------------------
CREATE TABLE ordenes (
    id                 BIGSERIAL PRIMARY KEY,
    optica_id          BIGINT       NOT NULL REFERENCES opticas(id),
    numero_orden       BIGINT       NOT NULL,
    cliente_id         BIGINT       NOT NULL REFERENCES clientes(id),
    receta_id          BIGINT REFERENCES recetas(id),
    estado             VARCHAR(30)  NOT NULL DEFAULT 'COTIZACION',
    fecha_prometida    DATE,
    observaciones      TEXT,
    subtotal_clp       BIGINT       NOT NULL DEFAULT 0,
    descuento_clp      BIGINT       NOT NULL DEFAULT 0,
    total_clp          BIGINT       NOT NULL DEFAULT 0,
    costo_total_clp    BIGINT       NOT NULL DEFAULT 0,
    armazon_propio     BOOLEAN      NOT NULL DEFAULT FALSE,
    creado_por         BIGINT REFERENCES usuarios(id),
    creado_en          TIMESTAMP    NOT NULL DEFAULT NOW(),
    actualizado_en     TIMESTAMP    NOT NULL DEFAULT NOW(),
    entregado_en       TIMESTAMP,
    UNIQUE (optica_id, numero_orden),
    CONSTRAINT ck_ordenes_estado CHECK (estado IN ('COTIZACION', 'EN_LABORATORIO', 'EN_BISELADO', 'LISTO_PARA_ENTREGA', 'ENTREGADO', 'ANULADA')),
    CONSTRAINT ck_ordenes_montos CHECK (subtotal_clp >= 0 AND descuento_clp >= 0 AND total_clp >= 0)
);
CREATE INDEX ix_ordenes_optica_estado ON ordenes(optica_id, estado);
CREATE INDEX ix_ordenes_cliente ON ordenes(cliente_id);

CREATE TABLE orden_items (
    id                 BIGSERIAL PRIMARY KEY,
    orden_id           BIGINT       NOT NULL REFERENCES ordenes(id) ON DELETE CASCADE,
    producto_id        BIGINT REFERENCES productos(id),
    tipo               VARCHAR(30)  NOT NULL,
    descripcion        VARCHAR(250) NOT NULL,
    cantidad           INTEGER      NOT NULL DEFAULT 1,
    precio_unitario_clp BIGINT      NOT NULL DEFAULT 0,
    costo_unitario_clp BIGINT       NOT NULL DEFAULT 0,
    descuenta_stock    BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_orden_items_tipo CHECK (tipo IN ('ARMAZON', 'CRISTAL_STOCK', 'CRISTAL_LABORATORIO', 'ACCESORIO', 'SERVICIO')),
    CONSTRAINT ck_orden_items_cantidad CHECK (cantidad > 0)
);
CREATE INDEX ix_orden_items_orden ON orden_items(orden_id);

-- 7. Pagos y abonos (control interno de caja, no emite DTE) -----------
CREATE TABLE pagos (
    id          BIGSERIAL PRIMARY KEY,
    optica_id   BIGINT      NOT NULL REFERENCES opticas(id),
    orden_id    BIGINT      NOT NULL REFERENCES ordenes(id),
    monto_clp   BIGINT      NOT NULL,
    medio_pago  VARCHAR(20) NOT NULL,
    referencia  VARCHAR(120),
    registrado_por BIGINT REFERENCES usuarios(id),
    registrado_en  TIMESTAMP NOT NULL DEFAULT NOW(),
    anulado     BOOLEAN     NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_pagos_medio CHECK (medio_pago IN ('EFECTIVO', 'TARJETA', 'TRANSFERENCIA')),
    CONSTRAINT ck_pagos_monto CHECK (monto_clp > 0)
);
CREATE INDEX ix_pagos_optica_fecha ON pagos(optica_id, registrado_en);
CREATE INDEX ix_pagos_orden ON pagos(orden_id);

-- 8. Fase 2: Agenda del tecnologo medico ------------------------------
CREATE TABLE citas (
    id                 BIGSERIAL PRIMARY KEY,
    optica_id          BIGINT       NOT NULL REFERENCES opticas(id),
    cliente_id         BIGINT REFERENCES clientes(id),
    paciente_nombre    VARCHAR(150) NOT NULL,
    paciente_rut       VARCHAR(20),
    paciente_telefono  VARCHAR(30),
    profesional_nombre VARCHAR(150) NOT NULL,
    box                VARCHAR(40),
    inicio             TIMESTAMP    NOT NULL,
    fin                TIMESTAMP    NOT NULL,
    estado             VARCHAR(20)  NOT NULL DEFAULT 'AGENDADA',
    notas              TEXT,
    receta_id          BIGINT REFERENCES recetas(id),
    creado_en          TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_citas_estado CHECK (estado IN ('AGENDADA', 'CONFIRMADA', 'ATENDIDA', 'NO_ASISTIO', 'CANCELADA')),
    CONSTRAINT ck_citas_rango CHECK (fin > inicio)
);
CREATE INDEX ix_citas_optica_inicio ON citas(optica_id, inicio);
