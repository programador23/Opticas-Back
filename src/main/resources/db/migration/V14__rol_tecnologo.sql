-- Rol TECNOLOGO: usuario que opera la agenda y las recetas de su propio
-- gabinete. Se vincula a un profesional de agenda, que es quien define los
-- horarios y la duracion de las citas.

ALTER TABLE usuarios DROP CONSTRAINT ck_usuarios_rol;
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_rol
    CHECK (rol IN ('MASTER', 'ADMIN_OPTICA', 'VENDEDOR', 'TECNOLOGO'));

-- Vinculo con el profesional de agenda. Solo aplica al rol TECNOLOGO.
ALTER TABLE usuarios ADD COLUMN profesional_id BIGINT
    REFERENCES profesionales_agenda(id);

CREATE INDEX ix_usuarios_profesional ON usuarios (profesional_id);

-- Un TECNOLOGO siempre tiene profesional asignado; los demas roles nunca.
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_tecnologo_profesional CHECK (
    (rol = 'TECNOLOGO' AND profesional_id IS NOT NULL)
    OR (rol <> 'TECNOLOGO' AND profesional_id IS NULL)
);

-- Un profesional no puede tener mas de un usuario asociado.
CREATE UNIQUE INDEX ux_usuarios_profesional ON usuarios (profesional_id)
    WHERE profesional_id IS NOT NULL;
