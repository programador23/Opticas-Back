-- =====================================================================
-- Login con Google.
--
-- El usuario puede entrar con su cuenta de Google en vez de contrasena.
-- Se guarda el "sub" (identificador estable de Google) y se deja
-- password_hash nullable: una cuenta creada solo con Google no tiene
-- contrasena local.
-- =====================================================================

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS google_sub VARCHAR(64);

-- Un mismo sub de Google no puede quedar asociado a dos usuarios.
CREATE UNIQUE INDEX IF NOT EXISTS ux_usuarios_google_sub
    ON usuarios(google_sub) WHERE google_sub IS NOT NULL;

-- Una cuenta sin contrasena solo puede entrar con Google.
ALTER TABLE usuarios ALTER COLUMN password_hash DROP NOT NULL;

ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_credencial CHECK (
    password_hash IS NOT NULL OR google_sub IS NOT NULL
);
