-- =====================================================================
-- Administrador Master: usuario de plataforma que no pertenece a una
-- optica y puede operar sobre cualquiera de ellas.
-- =====================================================================

-- El usuario master no tiene optica propia.
ALTER TABLE usuarios ALTER COLUMN optica_id DROP NOT NULL;

ALTER TABLE usuarios DROP CONSTRAINT ck_usuarios_rol;
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_rol
    CHECK (rol IN ('MASTER', 'ADMIN_OPTICA', 'VENDEDOR'));

-- Un MASTER nunca tiene optica; los demas roles siempre la tienen.
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_master_sin_optica CHECK (
    (rol = 'MASTER' AND optica_id IS NULL)
    OR (rol <> 'MASTER' AND optica_id IS NOT NULL)
);

-- El RUT de la empresa identifica a la optica ante el master.
CREATE UNIQUE INDEX ux_opticas_rut_empresa ON opticas(rut_empresa);

-- Usuario master inicial. Password: master1234
INSERT INTO usuarios (optica_id, nombre, email, password_hash, rol) VALUES
    (NULL, 'Administrador Master', 'master@opticas.cl',
     '$2a$10$ZW6cwGNF3FcxHlBh5RZNoeog6YzsztY8UZf0Ar0QuMb9wjy61Dqtm', 'MASTER');
