package cl.opticas.api.inicio;

import java.time.LocalDate;
import java.util.List;

/**
 * Resumen del dia para la pantalla de inicio.
 *
 * <p>El objetivo es que el administrador sepa como va el dia sin entrar a
 * Reportes: cuanto vendio, cuanto le deben, que esta atrasado y que se esta
 * por agotar.
 */
public record InicioDto(
        LocalDate fecha,
        /** Ventas cobradas hoy (pagos registrados), por medio de pago. */
        long cobradoHoyClp,
        long cobradoEfectivoClp,
        long cobradoTarjetaClp,
        long cobradoTransferenciaClp,
        /** Ordenes confirmadas hoy (no cotizaciones). */
        int ventasHoy,
        /** Saldo total por cobrar de ordenes activas. */
        long porCobrarClp,
        int ordenesPorCobrar,
        /** Ordenes activas cuya fecha prometida ya paso. */
        int ordenesAtrasadas,
        /** Cotizaciones vigentes en el tablero. */
        int cotizacionesVigentes,
        /** Citas de hoy. */
        int citasHoy,
        /** Productos en o bajo el minimo de stock. */
        int productosStockBajo,
        List<OrdenResumen> atrasadas,
        List<OrdenResumen> listasParaEntrega,
        List<CitaResumen> proximasCitas
) {

    /** Orden relevante para el resumen del dia. */
    public record OrdenResumen(
            Long id,
            Long numeroOrden,
            String clienteNombre,
            String estado,
            long saldoClp,
            LocalDate fechaPrometida,
            int diasAtraso
    ) {
    }

    /** Cita del dia. */
    public record CitaResumen(
            Long id,
            String hora,
            String clienteNombre,
            String profesionalNombre,
            String estado
    ) {
    }
}
