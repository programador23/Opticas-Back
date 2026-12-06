package cl.opticas.api.ordenes;

import cl.opticas.api.comun.EstadoOrden;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Transiciones validas del ciclo de vida de una orden.
 *
 * <p>El tablero de taller muestra las columnas en orden, pero eso es solo
 * presentacion: sin esta tabla cualquier cliente podia saltar de COTIZACION a
 * ENTREGADO y la trazabilidad del taller quedaba en nada.
 *
 * <p>El flujo es de una sola direccion: cada orden avanza al estado siguiente
 * y no vuelve. Si hubo un error de digitacion se corrige en el meson antes de
 * confirmar, no reescribiendo el historial del taller.
 *
 * <p>Las cotizaciones no se anulan a mano: vencen solas y se eliminan.
 */
public final class TransicionesOrden {

    private TransicionesOrden() {
    }

    /** Estado siguiente en el flujo normal de produccion. */
    private static final Map<EstadoOrden, EstadoOrden> SIGUIENTE = Map.of(
            EstadoOrden.EN_LABORATORIO, EstadoOrden.EN_BISELADO,
            EstadoOrden.EN_BISELADO, EstadoOrden.LISTO_PARA_ENTREGA,
            EstadoOrden.LISTO_PARA_ENTREGA, EstadoOrden.ENTREGADO
    );

    public static EstadoOrden siguiente(EstadoOrden actual) {
        return SIGUIENTE.get(actual);
    }

    /**
     * Estados a los que se puede pasar desde {@code actual}. Solo el
     * siguiente: el flujo no retrocede.
     */
    public static Set<EstadoOrden> permitidos(EstadoOrden actual) {
        if (actual == null) {
            return EnumSet.noneOf(EstadoOrden.class);
        }
        EstadoOrden siguiente = SIGUIENTE.get(actual);
        return siguiente == null
                ? EnumSet.noneOf(EstadoOrden.class)
                : EnumSet.of(siguiente);
    }

    public static boolean esPermitida(EstadoOrden actual, EstadoOrden destino) {
        return destino != null && permitidos(actual).contains(destino);
    }

    /** Un estado final ya no admite cambios. */
    public static boolean esFinal(EstadoOrden estado) {
        return estado == EstadoOrden.ENTREGADO || estado == EstadoOrden.ANULADA;
    }
}
