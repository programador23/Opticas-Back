CREATE TABLE profesionales_agenda (
    id BIGSERIAL PRIMARY KEY,
    optica_id BIGINT NOT NULL REFERENCES opticas(id),
    nombre VARCHAR(150) NOT NULL,
    duracion_minutos INTEGER NOT NULL CHECK (duracion_minutos BETWEEN 1 AND 1440),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (id, optica_id)
);
CREATE UNIQUE INDEX ux_profesionales_agenda_nombre ON profesionales_agenda (optica_id, lower(trim(nombre)));

CREATE TABLE horarios_agenda (
    id BIGSERIAL PRIMARY KEY,
    profesional_id BIGINT NOT NULL REFERENCES profesionales_agenda(id) ON DELETE CASCADE,
    dia_semana INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
    inicio TIME NOT NULL,
    fin TIME NOT NULL,
    CHECK (fin > inicio)
);
CREATE INDEX ix_horarios_agenda_profesional ON horarios_agenda (profesional_id);

ALTER TABLE citas ADD COLUMN profesional_id BIGINT;
ALTER TABLE citas ADD CONSTRAINT fk_citas_profesional_optica
    FOREIGN KEY (profesional_id, optica_id) REFERENCES profesionales_agenda(id, optica_id);
CREATE INDEX ix_citas_profesional_inicio ON citas (optica_id, profesional_id, inicio);
