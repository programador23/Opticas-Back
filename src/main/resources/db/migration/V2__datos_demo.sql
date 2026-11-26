-- =====================================================================
-- Datos de demostracion para desarrollo local.
-- Password de todos los usuarios demo: demo1234
-- =====================================================================

INSERT INTO opticas (id, nombre, rut_empresa, direccion, comuna, telefono) VALUES
    (1, 'Optica Vision Clara', '76.543.210-8', 'Av. Providencia 1234', 'Providencia', '+56 9 8765 4321'),
    (2, 'Optica Mirada Sur', '77.123.456-2', 'Calle Freire 456', 'Concepcion', '+56 9 1234 5678');
SELECT setval('opticas_id_seq', 2, true);

INSERT INTO usuarios (optica_id, nombre, email, password_hash, rol) VALUES
    (1, 'Carolina Munoz', 'admin@visionclara.cl', '$2b$10$dyW7/drcJZI3DjSF5N7UR.aNGrMIQn6v67FWZSRFIjuDuYz05q3uu', 'ADMIN_OPTICA'),
    (1, 'Diego Fuentes', 'vendedor@visionclara.cl', '$2b$10$dyW7/drcJZI3DjSF5N7UR.aNGrMIQn6v67FWZSRFIjuDuYz05q3uu', 'VENDEDOR'),
    (2, 'Paula Rojas', 'admin@miradasur.cl', '$2b$10$dyW7/drcJZI3DjSF5N7UR.aNGrMIQn6v67FWZSRFIjuDuYz05q3uu', 'ADMIN_OPTICA');

INSERT INTO correlativos (optica_id, tipo, ultimo_folio) VALUES
    (1, 'FOLIO_LIBRO', 0),
    (1, 'NUMERO_ORDEN', 0),
    (2, 'FOLIO_LIBRO', 0),
    (2, 'NUMERO_ORDEN', 0);

INSERT INTO clientes (optica_id, rut, nombre_completo, telefono_whatsapp, email) VALUES
    (1, '12.345.678-5', 'Maria Gonzalez Perez', '+56911112222', 'maria.gonzalez@correo.cl'),
    (1, '9.876.543-3', 'Jorge Ramirez Soto', '+56933334444', NULL),
    (1, '15.222.333-4', 'Ana Lucia Torres', '+56955556666', 'ana.torres@correo.cl'),
    (2, '18.111.222-9', 'Pedro Cardenas Vega', '+56977778888', NULL);

INSERT INTO productos (optica_id, sku, tipo, marca, modelo, color, material, precio_venta_clp, costo_clp, stock_actual, stock_minimo) VALUES
    (1, 'ARM-001', 'ARMAZON', 'Ray Ban', 'RB5154 Clubmaster', 'Negro', 'Acetato', 89900, 45000, 6, 2),
    (1, 'ARM-002', 'ARMAZON', 'Vogue', 'VO5230', 'Tortoise', 'Acetato', 54900, 24000, 3, 2),
    (1, 'ARM-003', 'ARMAZON', 'Carrera', 'CA8822', 'Azul', 'Metal', 74900, 36000, 1, 2),
    (1, 'ARM-004', 'ARMAZON', 'Infantil Kids', 'KID-220', 'Rosado', 'TR90', 39900, 15000, 4, 1),
    (2, 'ARM-101', 'ARMAZON', 'Ray Ban', 'RB2140 Wayfarer', 'Negro', 'Acetato', 95900, 48000, 5, 2);

INSERT INTO productos (optica_id, sku, tipo, tipo_cristal, tratamientos, precio_venta_clp, costo_clp, stock_actual, stock_minimo) VALUES
    (1, 'CRI-001', 'CRISTAL_STOCK', 'MONOFOCAL', 'Antirreflejo', 29900, 12000, 20, 5),
    (1, 'CRI-002', 'CRISTAL_STOCK', 'MONOFOCAL', 'Antirreflejo + Filtro azul', 39900, 16000, 15, 5),
    (1, 'CRI-003', 'CRISTAL_STOCK', 'MULTIFOCAL', 'Antirreflejo + Fotocromatico', 129900, 62000, 4, 2),
    (2, 'CRI-101', 'CRISTAL_STOCK', 'MONOFOCAL', 'Antirreflejo', 27900, 11000, 12, 4);

INSERT INTO productos (optica_id, sku, tipo, marca, modelo, precio_venta_clp, costo_clp, stock_actual, stock_minimo) VALUES
    (1, 'ACC-001', 'ACCESORIO', 'Generico', 'Estuche rigido', 5900, 2000, 30, 10),
    (1, 'ACC-002', 'ACCESORIO', 'Generico', 'Pano microfibra', 1990, 500, 50, 15);
