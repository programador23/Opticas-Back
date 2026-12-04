-- Ofertas y promociones sobre los planes. Se aplican al momento de activar
-- una suscripcion: el precio de lista del plan no se modifica.

CREATE TABLE promociones (
    id             BIGSERIAL PRIMARY KEY,
    codigo         VARCHAR(30)  NOT NULL UNIQUE,
    nombre         VARCHAR(80)  NOT NULL,
    descripcion    VARCHAR(300),
    -- NULL significa que aplica a todos los planes.
    plan_id        BIGINT       REFERENCES planes(id),
    tipo           VARCHAR(20)  NOT NULL CHECK (tipo IN ('PORCENTAJE', 'MONTO_FIJO')),
    valor          BIGINT       NOT NULL CHECK (valor > 0),
    vigente_desde  DATE         NOT NULL,
    vigente_hasta  DATE         NOT NULL,
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creada_en      TIMESTAMP    NOT NULL DEFAULT NOW(),
    actualizada_en TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_promociones_rango CHECK (vigente_hasta >= vigente_desde),
    CONSTRAINT ck_promociones_porcentaje CHECK (tipo <> 'PORCENTAJE' OR valor <= 100)
);

CREATE INDEX ix_promociones_plan ON promociones (plan_id);

-- La promocion aplicada queda registrada en la suscripcion para poder
-- reconstruir cuanto se cobro y por que.
ALTER TABLE suscripciones ADD COLUMN promocion_id BIGINT REFERENCES promociones(id);
ALTER TABLE suscripciones ADD COLUMN descuento_clp BIGINT NOT NULL DEFAULT 0
    CHECK (descuento_clp >= 0);
