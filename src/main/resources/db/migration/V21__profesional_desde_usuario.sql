-- Invierte el vinculo entre usuarios y profesionales de agenda.
--
-- Antes: usuarios.profesional_id -> profesionales_agenda(id). El profesional
-- nacia suelto y despues se le colgaba un usuario. Eso dejaba profesionales
-- huerfanos (sin acceso al sistema y sin forma de saber a quien pertenecen) y
-- obligaba a crear el horario antes que la persona.
--
-- Ahora: profesionales_agenda.usuario_id -> usuarios(id). El profesional nace
-- del usuario que atiende. Un profesional externo (atiende pero no entra al
-- sistema) simplemente queda con usuario_id NULL.
--
-- ON DELETE SET NULL: si se borra el usuario, el profesional sobrevive como
-- externo para no romper la trazabilidad de sus citas y fichas.

ALTER TABLE profesionales_agenda ADD COLUMN usuario_id BIGINT;

-- Migra los vinculos existentes antes de eliminar la columna vieja.
UPDATE profesionales_agenda p
   SET usuario_id = u.id
  FROM usuarios u
 WHERE u.profesional_id = p.id;

ALTER TABLE profesionales_agenda
    ADD CONSTRAINT fk_profesionales_usuario
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL;

-- Un usuario tiene a lo sumo un profesional de agenda.
CREATE UNIQUE INDEX ux_profesionales_usuario ON profesionales_agenda (usuario_id)
    WHERE usuario_id IS NOT NULL;

-- El vinculo inverso ya no se usa. El CHECK y los indices caen con la columna.
ALTER TABLE usuarios DROP CONSTRAINT ck_usuarios_profesional;
ALTER TABLE usuarios DROP COLUMN profesional_id;

COMMENT ON COLUMN profesionales_agenda.usuario_id IS
    'Usuario que atiende con este profesional. NULL = profesional externo sin acceso al sistema.';
