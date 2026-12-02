ALTER TABLE opticas ADD COLUMN slug VARCHAR(180);
CREATE UNIQUE INDEX ux_opticas_slug ON opticas (slug);

CREATE FUNCTION optica_slug_base(nombre TEXT) RETURNS TEXT
LANGUAGE SQL IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT COALESCE(NULLIF(
        BTRIM(REGEXP_REPLACE(
            LOWER(REGEXP_REPLACE(NORMALIZE(nombre, NFD), U&'[\0300-\036F]', '', 'g') COLLATE "C"),
            '[^a-z0-9]+', '-', 'g'), '-'), ''), 'optica')
$$;

CREATE FUNCTION optica_generar_slug(nombre TEXT) RETURNS TEXT
LANGUAGE plpgsql AS $$
DECLARE
    base TEXT := optica_slug_base(nombre);
    candidato TEXT := base;
    sufijo BIGINT := 2;
BEGIN
    PERFORM pg_advisory_xact_lock(7340521957001);
    WHILE EXISTS (SELECT 1 FROM opticas WHERE slug = candidato) LOOP
        candidato := base || '-' || sufijo;
        sufijo := sufijo + 1;
    END LOOP;
    RETURN candidato;
END
$$;

DO $$
DECLARE
    optica RECORD;
BEGIN
    FOR optica IN SELECT id, nombre FROM opticas ORDER BY id LOOP
        UPDATE opticas SET slug = optica_generar_slug(optica.nombre) WHERE id = optica.id;
    END LOOP;
END
$$;

ALTER TABLE opticas ALTER COLUMN slug SET NOT NULL;
ALTER TABLE opticas ADD CONSTRAINT ck_opticas_slug_formato
    CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$');
