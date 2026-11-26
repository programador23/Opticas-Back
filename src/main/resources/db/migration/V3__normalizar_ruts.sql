-- =====================================================================
-- 1) Normaliza los RUT al formato canonico "12345678-5" (sin puntos).
--    La busqueda por RUT compara contra el valor normalizado que produce
--    cl.opticas.api.comun.Rut.
-- 2) Corrige digitos verificadores de los datos de demostracion para que
--    cumplan el modulo 11.
-- =====================================================================

UPDATE clientes
SET rut = UPPER(REPLACE(REPLACE(REPLACE(rut, '.', ''), ' ', ''), '–', '-'))
WHERE rut LIKE '%.%' OR rut LIKE '% %';

UPDATE recetas
SET profesional_rut = UPPER(REPLACE(REPLACE(REPLACE(profesional_rut, '.', ''), ' ', ''), '–', '-'))
WHERE profesional_rut IS NOT NULL
  AND (profesional_rut LIKE '%.%' OR profesional_rut LIKE '% %');

UPDATE citas
SET paciente_rut = UPPER(REPLACE(REPLACE(REPLACE(paciente_rut, '.', ''), ' ', ''), '–', '-'))
WHERE paciente_rut IS NOT NULL
  AND (paciente_rut LIKE '%.%' OR paciente_rut LIKE '% %');

-- Digitos verificadores corregidos (modulo 11) para los datos demo.
UPDATE clientes SET rut = '15222333-1' WHERE rut IN ('15222333-4', '15.222.333-4');
UPDATE clientes SET rut = '18111222-0' WHERE rut IN ('18111222-9', '18.111.222-9');

UPDATE opticas SET rut_empresa = '76543210-3' WHERE rut_empresa IN ('76543210-8', '76.543.210-8');
UPDATE opticas SET rut_empresa = '77123456-9' WHERE rut_empresa IN ('77123456-2', '77.123.456-2');
