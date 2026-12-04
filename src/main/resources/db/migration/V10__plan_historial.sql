-- Historial de cambios en los planes comerciales. Permite auditar quien
-- cambio un precio y cuando, sin depender de logs de aplicacion.

ALTER TABLE planes ADD COLUMN actualizada_en TIMESTAMP NOT NULL DEFAULT NOW();

CREATE TABLE plan_historial (
    id             BIGSERIAL PRIMARY KEY,
    plan_id        BIGINT       NOT NULL REFERENCES planes(id),
    campo          VARCHAR(40)  NOT NULL,
    valor_anterior VARCHAR(300),
    valor_nuevo    VARCHAR(300),
    usuario_id     BIGINT       REFERENCES usuarios(id),
    creada_en      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX ix_plan_historial_plan ON plan_historial (plan_id, creada_en DESC);
