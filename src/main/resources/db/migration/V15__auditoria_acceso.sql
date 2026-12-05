-- Registro de auditoria de acceso a datos personales.
-- Ley 21.719 (vigencia dic-2026): los datos de salud son categoria sensible,
-- por lo que el responsable debe poder acreditar quien accedio a que.
--
-- La tabla es append-only: el trigger impide UPDATE y DELETE. La retencion se
-- resuelve particionando, no borrando.

CREATE TABLE auditoria_acceso (
    id            BIGSERIAL PRIMARY KEY,
    -- Nulo en login fallido y en el master sin optica elegida.
    optica_id     BIGINT,
    -- Denormalizado: sobrevive si la optica se renombra o se elimina.
    optica_nombre VARCHAR(120),
    usuario_id    BIGINT,
    -- Denormalizados: el registro debe seguir diciendo quien fue aunque el
    -- usuario se elimine. Por eso no hay FK a usuarios.
    usuario_email VARCHAR(150) NOT NULL,
    usuario_rol   VARCHAR(30)  NOT NULL,
    recurso       VARCHAR(40)  NOT NULL,
    recurso_id    BIGINT,
    accion        VARCHAR(20)  NOT NULL,
    resultado     VARCHAR(20)  NOT NULL,
    ip            VARCHAR(45),
    -- Solo "Chrome / Windows": el user-agent completo no aporta y pesa 5 veces mas.
    agente        VARCHAR(60),
    ocurrido_en   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Actividad de una optica, mas reciente primero.
CREATE INDEX ix_auditoria_optica_fecha
    ON auditoria_acceso (optica_id, ocurrido_en DESC);

-- Derecho de acceso: quien accedio a este paciente o a esta receta.
CREATE INDEX ix_auditoria_recurso
    ON auditoria_acceso (recurso, recurso_id, ocurrido_en DESC);

-- El login fallido no tiene optica_id: se busca por correo.
CREATE INDEX ix_auditoria_denegado
    ON auditoria_acceso (usuario_email, ocurrido_en DESC)
    WHERE resultado = 'DENEGADO';

CREATE OR REPLACE FUNCTION auditoria_solo_insercion() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'La auditoria es de solo insercion';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_auditoria_inmutable
    BEFORE UPDATE OR DELETE ON auditoria_acceso
    FOR EACH ROW EXECUTE FUNCTION auditoria_solo_insercion();
