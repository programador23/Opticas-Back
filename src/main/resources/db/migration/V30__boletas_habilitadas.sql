-- Interruptor explicito de boletas electronicas por optica.
--
-- Antes bastaba con tener datos tributarios y certificado para que el sistema
-- intentara emitir. Ahora la optica decide si usa boletas electronicas: sin
-- este interruptor el modulo queda apagado y el meson no ofrece el boton.
--
-- Las opticas que ya tenian datos tributarios cargados se dejan activas para
-- no romper una configuracion existente.
ALTER TABLE datos_tributarios_optica
    ADD COLUMN boletas_habilitadas BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE datos_tributarios_optica
SET boletas_habilitadas = TRUE
WHERE boletas_certificadas = TRUE;
