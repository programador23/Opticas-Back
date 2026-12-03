-- Color de marca por optica. Se guarda como hex #RRGGBB y define la paleta
-- de la interfaz que ve esa optica. El valor por defecto es el azul de Enfoca.
ALTER TABLE opticas ADD COLUMN color_marca VARCHAR(7) NOT NULL DEFAULT '#254EEB';

ALTER TABLE opticas ADD CONSTRAINT ck_opticas_color_marca
    CHECK (color_marca ~ '^#[0-9A-Fa-f]{6}$');
