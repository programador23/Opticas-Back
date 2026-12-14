-- =====================================================================
-- Lentes de sol como tipo de producto y de item de orden.
--
-- Se venden como un producto de inventario: descuentan stock igual que un
-- armazon o un cristal en stock. Se agrega a las dos restricciones porque
-- el tipo se guarda como texto tanto en productos como en orden_items.
-- =====================================================================

ALTER TABLE productos
    DROP CONSTRAINT ck_productos_tipo;

ALTER TABLE productos
    ADD CONSTRAINT ck_productos_tipo
        CHECK (tipo IN ('ARMAZON', 'CRISTAL_STOCK', 'ACCESORIO', 'LENTE_SOL'));

ALTER TABLE orden_items
    DROP CONSTRAINT ck_orden_items_tipo;

ALTER TABLE orden_items
    ADD CONSTRAINT ck_orden_items_tipo
        CHECK (tipo IN ('ARMAZON', 'CRISTAL_STOCK', 'CRISTAL_LABORATORIO', 'ACCESORIO', 'LENTE_SOL', 'SERVICIO'));
