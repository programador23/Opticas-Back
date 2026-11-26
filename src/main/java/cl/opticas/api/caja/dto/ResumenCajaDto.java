package cl.opticas.api.caja.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Cuadratura de caja por medio de pago y saldos pendientes.
 * Cuando el rango abarca mas de un dia, {@code dias} trae el desglose diario.
 */
public record ResumenCajaDto(
        LocalDate desde,
        LocalDate hasta,
        long totalEfectivoClp,
        long totalTarjetaClp,
        long totalTransferenciaClp,
        long totalDiaClp,
        int cantidadPagos,
        List<DiaDto> dias,
        List<MovimientoDto> movimientos,
        List<SaldoPendienteDto> saldosPendientes
) {

    /** Totales de un dia dentro del rango consultado. */
    public record DiaDto(
            LocalDate fecha,
            long efectivoClp,
            long tarjetaClp,
            long transferenciaClp,
            long totalClp,
            int cantidadPagos
    ) {
    }

    public record MovimientoDto(
            Long pagoId,
            Long ordenId,
            Long numeroOrden,
            String clienteNombre,
            long montoClp,
            String medioPago,
            String referencia,
            java.time.LocalDateTime registradoEn
    ) {
    }

    public record SaldoPendienteDto(
            Long ordenId,
            Long numeroOrden,
            String clienteNombre,
            long totalClp,
            long abonadoClp,
            long saldoClp,
            String estado,
            LocalDate fechaPrometida
    ) {
    }
}
