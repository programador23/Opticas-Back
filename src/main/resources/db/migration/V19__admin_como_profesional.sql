-- Optica atendida por una sola persona: el dueno administra y atiende.
--
-- La ficha clinica la registra quien efectua la prestacion (Decreto 41/2012),
-- asi que el ADMIN_OPTICA tambien necesita un profesional de agenda propio
-- para firmar sus fichas y recetas. Antes el CHECK solo lo permitia al
-- TECNOLOGO, lo que obligaba a crear un segundo usuario para la misma persona.
--
-- Reglas nuevas:
--   TECNOLOGO    -> profesional_id obligatorio (atiende siempre)
--   ADMIN_OPTICA -> profesional_id opcional (atiende solo si la optica es de
--                   una sola persona; si no, solo administra)
--   VENDEDOR     -> sin profesional_id
--   MASTER       -> sin profesional_id

ALTER TABLE usuarios DROP CONSTRAINT ck_usuarios_tecnologo_profesional;

ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_profesional CHECK (
    (rol = 'TECNOLOGO' AND profesional_id IS NOT NULL)
    OR (rol = 'ADMIN_OPTICA')
    OR (rol IN ('VENDEDOR', 'MASTER') AND profesional_id IS NULL)
);
