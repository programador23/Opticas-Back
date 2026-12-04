-- Cobro de suscripciones con Mercado Pago (Checkout Pro).
-- La tabla `pagos` existente registra la cuadratura de caja de las ordenes,
-- asi que el cobro de la plataforma va en su propia tabla.

CREATE TABLE pagos_suscripcion (
    id                BIGSERIAL PRIMARY KEY,
    optica_id         BIGINT       NOT NULL REFERENCES opticas(id),
    -- Se completa recien cuando el pago se aprueba y se crea la suscripcion.
    suscripcion_id    BIGINT       REFERENCES suscripciones(id),
    plan_id           BIGINT       NOT NULL REFERENCES planes(id),
    ciclo             VARCHAR(10)  NOT NULL CHECK (ciclo IN ('MENSUAL', 'ANUAL')),
    monto_clp         BIGINT       NOT NULL CHECK (monto_clp > 0),
    descuento_clp     BIGINT       NOT NULL DEFAULT 0 CHECK (descuento_clp >= 0),
    promocion_id      BIGINT       REFERENCES promociones(id),
    estado            VARCHAR(20)  NOT NULL
        CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECHAZADO', 'CANCELADO', 'EXPIRADO')),
    proveedor         VARCHAR(20)  NOT NULL DEFAULT 'MERCADO_PAGO',
    -- Identificadores del proveedor. En modo simulado quedan con prefijo SIM-.
    preferencia_id    VARCHAR(120),
    pago_externo_id   VARCHAR(120),
    url_checkout      VARCHAR(500),
    -- Quien inicio el pago: el admin de la optica o el master.
    creado_por        BIGINT       REFERENCES usuarios(id),
    creado_en         TIMESTAMP    NOT NULL DEFAULT NOW(),
    actualizado_en    TIMESTAMP    NOT NULL DEFAULT NOW(),
    pagado_en         TIMESTAMP
);

CREATE INDEX ix_pagos_suscripcion_optica ON pagos_suscripcion (optica_id, creado_en DESC);
CREATE INDEX ix_pagos_suscripcion_estado ON pagos_suscripcion (estado);
CREATE UNIQUE INDEX ux_pagos_suscripcion_preferencia
    ON pagos_suscripcion (preferencia_id)
    WHERE preferencia_id IS NOT NULL;
CREATE UNIQUE INDEX ux_pagos_suscripcion_externo
    ON pagos_suscripcion (pago_externo_id)
    WHERE pago_externo_id IS NOT NULL;

-- Un pago pendiente por optica a la vez: evita que el usuario abra dos
-- checkouts y termine pagando dos veces el mismo periodo.
CREATE UNIQUE INDEX ux_pagos_suscripcion_pendiente
    ON pagos_suscripcion (optica_id)
    WHERE estado = 'PENDIENTE';
