package cl.opticas.api.reportes.dto;

import java.time.LocalDate;
import java.util.List;

/** Margen neto real: precio de venta contra costo de armazon y laboratorio. */
public record ReporteMargenesDto(
        LocalDate desde,
        LocalDate hasta,
        long totalVentasClp,
        long totalCostosClp,
        long utilidadClp,
        double margenPorcentaje,
        int cantidadOrdenes,
        List<LineaMargenDto> ordenes
) {

    public record LineaMargenDto(
            Long ordenId,
            Long numeroOrden,
            String clienteNombre,
            LocalDate fecha,
            String estado,
            long ventaClp,
            long costoClp,
            long utilidadClp,
            double margenPorcentaje
    ) {
    }
}
