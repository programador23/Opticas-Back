-- Ficha clinica de la atencion optometrica.
--
-- Decreto 41/2012 MINSAL: la ficha la registra el profesional que efectua la
-- prestacion, en el acto o inmediatamente despues, con registro cronologico y
-- fechado. Ley 20.584 art. 13: se conserva al menos 15 anos.
--
-- Alcance acotado a la consulta de refraccion, que es lo que hace un tecnologo
-- medico en una optica. Queratometria, biomicroscopia y campo visual quedan
-- fuera a proposito.

CREATE TABLE atenciones_clinicas (
    id                BIGSERIAL PRIMARY KEY,
    optica_id         BIGINT NOT NULL REFERENCES opticas(id),
    cliente_id        BIGINT NOT NULL REFERENCES clientes(id),
    profesional_id    BIGINT NOT NULL REFERENCES profesionales_agenda(id),
    -- Cita que origino la atencion, si la hubo.
    cita_id           BIGINT REFERENCES citas(id),
    fecha_hora        TIMESTAMPTZ NOT NULL DEFAULT now(),

    motivo_consulta   VARCHAR(300),
    -- Antecedentes en texto libre mas los tres que cambian la conducta.
    antecedentes      TEXT,
    usa_lentes        BOOLEAN NOT NULL DEFAULT false,
    cirugia_refractiva BOOLEAN NOT NULL DEFAULT false,
    diabetes          BOOLEAN NOT NULL DEFAULT false,

    -- Agudeza visual en escala decimal (0.1 a 1.0), lejos y cerca, sin y con
    -- correccion. Nula cuando no se midio.
    av_lejos_od_sc    NUMERIC(3, 2),
    av_lejos_oi_sc    NUMERIC(3, 2),
    av_lejos_od_cc    NUMERIC(3, 2),
    av_lejos_oi_cc    NUMERIC(3, 2),
    av_cerca_od_sc    NUMERIC(3, 2),
    av_cerca_oi_sc    NUMERIC(3, 2),
    av_cerca_od_cc    NUMERIC(3, 2),
    av_cerca_oi_cc    NUMERIC(3, 2),

    -- Refraccion objetiva del autorrefractometro. La subjetiva es la receta.
    obj_od_esfera     NUMERIC(5, 2),
    obj_od_cilindro   NUMERIC(5, 2),
    obj_od_eje        INTEGER,
    obj_oi_esfera     NUMERIC(5, 2),
    obj_oi_cilindro   NUMERIC(5, 2),
    obj_oi_eje        INTEGER,

    -- Presion intraocular en mmHg. Referencia normal 10 a 21.
    pio_od            NUMERIC(4, 1),
    pio_oi            NUMERIC(4, 1),

    -- Impresion diagnostica CIE-10 y plan.
    diagnostico_cie10 VARCHAR(10),
    diagnostico_texto VARCHAR(300),
    plan              TEXT,

    -- Ley 20.470: el tecnologo detecta alteraciones y deriva al oftalmologo.
    derivado          BOOLEAN NOT NULL DEFAULT false,
    motivo_derivacion VARCHAR(300),

    creado_en         TIMESTAMPTZ NOT NULL DEFAULT now(),
    creado_por        BIGINT REFERENCES usuarios(id),

    CONSTRAINT ck_atencion_av CHECK (
        (av_lejos_od_sc IS NULL OR av_lejos_od_sc BETWEEN 0 AND 2)
        AND (av_lejos_oi_sc IS NULL OR av_lejos_oi_sc BETWEEN 0 AND 2)
        AND (av_lejos_od_cc IS NULL OR av_lejos_od_cc BETWEEN 0 AND 2)
        AND (av_lejos_oi_cc IS NULL OR av_lejos_oi_cc BETWEEN 0 AND 2)
        AND (av_cerca_od_sc IS NULL OR av_cerca_od_sc BETWEEN 0 AND 2)
        AND (av_cerca_oi_sc IS NULL OR av_cerca_oi_sc BETWEEN 0 AND 2)
        AND (av_cerca_od_cc IS NULL OR av_cerca_od_cc BETWEEN 0 AND 2)
        AND (av_cerca_oi_cc IS NULL OR av_cerca_oi_cc BETWEEN 0 AND 2)
    ),
    CONSTRAINT ck_atencion_pio CHECK (
        (pio_od IS NULL OR pio_od BETWEEN 0 AND 80)
        AND (pio_oi IS NULL OR pio_oi BETWEEN 0 AND 80)
    ),
    -- Si se deriva, hay que decir por que.
    CONSTRAINT ck_atencion_derivacion CHECK (
        NOT derivado OR (motivo_derivacion IS NOT NULL AND motivo_derivacion <> '')
    )
);

-- Historial del paciente, mas reciente primero.
CREATE INDEX ix_atenciones_cliente
    ON atenciones_clinicas (optica_id, cliente_id, fecha_hora DESC);

-- Agenda del profesional.
CREATE INDEX ix_atenciones_profesional
    ON atenciones_clinicas (optica_id, profesional_id, fecha_hora DESC);

-- Una cita origina a lo sumo una atencion.
CREATE UNIQUE INDEX ux_atenciones_cita
    ON atenciones_clinicas (cita_id)
    WHERE cita_id IS NOT NULL;

-- La receta puede nacer de una atencion. Nulo en las recetas ya emitidas.
ALTER TABLE recetas ADD COLUMN atencion_id BIGINT
    REFERENCES atenciones_clinicas(id);

CREATE INDEX ix_recetas_atencion ON recetas (atencion_id)
    WHERE atencion_id IS NOT NULL;
