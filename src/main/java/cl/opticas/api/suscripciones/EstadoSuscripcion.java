package cl.opticas.api.suscripciones;

/**
 * Estado de la suscripcion. PRUEBA y ACTIVA permiten operar; VENCIDA y
 * CANCELADA bloquean el acceso de los usuarios de la optica.
 */
public enum EstadoSuscripcion {
    PRUEBA,
    ACTIVA,
    VENCIDA,
    CANCELADA
}
