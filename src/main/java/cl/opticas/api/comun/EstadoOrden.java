package cl.opticas.api.comun;

/** Estados del ciclo de vida de una orden de trabajo. */
public enum EstadoOrden {
    COTIZACION,
    EN_LABORATORIO,
    EN_BISELADO,
    LISTO_PARA_ENTREGA,
    ENTREGADO,
    ANULADA
}
