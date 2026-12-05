-- Convierte en periodo de prueba las suscripciones PREMIUM sin vencimiento
-- practico que creo V9.
--
-- V9 inserta una suscripcion PREMIUM ACTIVA hasta 2099 con monto 0 para toda
-- optica que ya existia. Eso deja a esas opticas sin cobro durante 73 anos.
-- Esta migracion las pasa a PRUEBA por 14 dias desde hoy, que es el mismo
-- periodo que recibe una optica nueva al registrarse.
--
-- Solo toca las filas que creo V9: PREMIUM, monto 0 y fin en 2099. Una optica
-- que ya pago un plan real no se modifica.
--
-- No elimina ninguna fila: cambia estado, fin y plan de las afectadas.

UPDATE suscripciones s
   SET estado = 'PRUEBA',
       plan_id = (SELECT p.id FROM planes p WHERE p.codigo = 'BASICO'),
       ciclo = 'MENSUAL',
       inicio = CURRENT_DATE,
       fin = CURRENT_DATE + INTERVAL '14 days',
       actualizada_en = NOW()
  FROM planes p
 WHERE p.id = s.plan_id
   AND p.codigo = 'PREMIUM'
   AND s.estado = 'ACTIVA'
   AND s.monto_clp = 0
   AND s.fin = DATE '2099-12-31';

-- El cupo de usuarios debe seguir al plan nuevo. V22 ya lo sincronizo con
-- PREMIUM (ilimitado); ahora el plan es BASICO y el tope es 3.
UPDATE opticas o
   SET max_usuarios = p.max_usuarios
  FROM suscripciones s
  JOIN planes p ON p.id = s.plan_id
 WHERE s.optica_id = o.id
   AND s.estado IN ('PRUEBA', 'ACTIVA')
   AND o.max_usuarios IS DISTINCT FROM p.max_usuarios;
