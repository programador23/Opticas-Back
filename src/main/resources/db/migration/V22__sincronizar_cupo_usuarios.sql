-- Sincroniza el tope de usuarios de cada optica con el plan que tiene activo.
--
-- V9 crea una suscripcion PREMIUM sin vencimiento practico (2099) para todas
-- las opticas que ya existian, y V20 fija opticas.max_usuarios en 3. El
-- resultado es una optica con plan PREMIUM (usuarios ilimitados) pero limitada
-- a 3 usuarios.
--
-- Esta migracion solo corrige esa inconsistencia: no agrega ni elimina filas.
-- El tope queda igual al del plan; NULL en el plan significa ilimitado.

UPDATE opticas o
   SET max_usuarios = p.max_usuarios
  FROM suscripciones s
  JOIN planes p ON p.id = s.plan_id
 WHERE s.optica_id = o.id
   AND s.estado IN ('PRUEBA', 'ACTIVA')
   AND o.max_usuarios IS DISTINCT FROM p.max_usuarios;

COMMENT ON COLUMN opticas.max_usuarios IS
    'Tope de usuarios activos. NULL = ilimitado. Lo fija el plan contratado.';
