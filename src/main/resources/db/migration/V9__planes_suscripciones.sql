-- Planes comerciales y suscripciones por optica (sucursal).
-- Se cobra por optica: cada sucursal tiene su propia suscripcion.

CREATE TABLE planes (
    id                  BIGSERIAL PRIMARY KEY,
    codigo              VARCHAR(30)  NOT NULL UNIQUE,
    nombre              VARCHAR(80)  NOT NULL,
    descripcion         VARCHAR(300),
    precio_mensual_clp  BIGINT       NOT NULL CHECK (precio_mensual_clp >= 0),
    precio_anual_clp    BIGINT       NOT NULL CHECK (precio_anual_clp >= 0),
    -- NULL significa usuarios ilimitados.
    max_usuarios        INTEGER      CHECK (max_usuarios IS NULL OR max_usuarios > 0),
    destacado           BOOLEAN      NOT NULL DEFAULT FALSE,
    orden               INTEGER      NOT NULL DEFAULT 0,
    activo              BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO planes (codigo, nombre, descripcion, precio_mensual_clp, precio_anual_clp,
                    max_usuarios, destacado, orden) VALUES
    ('BASICO', 'Básico',
     'Mesón, libro de recetas MINSAL, taller, inventario, caja y agenda. Hasta 3 usuarios.',
     49900, 499000, 3, FALSE, 1),
    ('PRO', 'Pro',
     'Todo lo del plan Básico, usuarios ilimitados y reportes de márgenes con exportación.',
     79900, 799000, NULL, TRUE, 2),
    ('PREMIUM', 'Premium',
     'Todo lo del plan Pro, soporte prioritario y acompañamiento en la puesta en marcha.',
     99900, 999000, NULL, FALSE, 3);

CREATE TABLE suscripciones (
    id             BIGSERIAL PRIMARY KEY,
    optica_id      BIGINT      NOT NULL REFERENCES opticas(id),
    plan_id        BIGINT      NOT NULL REFERENCES planes(id),
    ciclo          VARCHAR(10) NOT NULL CHECK (ciclo IN ('MENSUAL', 'ANUAL')),
    estado         VARCHAR(20) NOT NULL CHECK (estado IN ('PRUEBA', 'ACTIVA', 'VENCIDA', 'CANCELADA')),
    inicio         DATE        NOT NULL,
    fin            DATE        NOT NULL,
    monto_clp      BIGINT      NOT NULL CHECK (monto_clp >= 0),
    creada_en      TIMESTAMP   NOT NULL DEFAULT NOW(),
    actualizada_en TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_suscripciones_rango CHECK (fin >= inicio)
);

CREATE INDEX ix_suscripciones_optica ON suscripciones (optica_id);

-- Una optica solo puede tener una suscripcion vigente a la vez.
CREATE UNIQUE INDEX ux_suscripciones_vigente
    ON suscripciones (optica_id)
    WHERE estado IN ('PRUEBA', 'ACTIVA');

-- Las opticas que ya existian quedan activas sin vencimiento practico: son
-- cuentas propias de la plataforma, no clientes con cobro.
INSERT INTO suscripciones (optica_id, plan_id, ciclo, estado, inicio, fin, monto_clp)
SELECT o.id, p.id, 'ANUAL', 'ACTIVA', CURRENT_DATE, DATE '2099-12-31', 0
FROM opticas o
CROSS JOIN planes p
WHERE p.codigo = 'PREMIUM';
