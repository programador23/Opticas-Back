-- Logo de la optica. Se guarda en la misma base para no depender de un
-- servicio externo ni del disco efimero de Cloud Run. El hash permite
-- cachear la imagen de forma inmutable en el navegador.
ALTER TABLE opticas ADD COLUMN logo BYTEA;
ALTER TABLE opticas ADD COLUMN logo_tipo VARCHAR(40);
ALTER TABLE opticas ADD COLUMN logo_hash VARCHAR(64);

ALTER TABLE opticas ADD CONSTRAINT ck_opticas_logo_completo
    CHECK (
        (logo IS NULL AND logo_tipo IS NULL AND logo_hash IS NULL)
        OR (logo IS NOT NULL AND logo_tipo IS NOT NULL AND logo_hash IS NOT NULL)
    );
