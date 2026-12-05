package cl.opticas.api.pagos;

/** Estados del cobro de una suscripcion. */
public enum EstadoPago {
    /** Checkout creado, el cliente todavia no paga. */
    PENDIENTE,
    /** Mercado Pago confirmo el pago y la suscripcion quedo activa. */
    APROBADO,
    /** Mercado Pago rechazo el pago. */
    RECHAZADO,
    /** El cliente abandono el checkout o lo cancelo. */
    CANCELADO,
    /** El checkout vencio sin pago. */
    EXPIRADO
}
