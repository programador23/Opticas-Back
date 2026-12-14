package cl.opticas.api.ordenes.dto;

import cl.opticas.api.comun.MedioPago;
import cl.opticas.api.recetas.dto.SolicitudReceta;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Payload de cotizacion o de confirmacion de venta desde el meson. */
public record SolicitudOrden(
        /**
         * Cliente de la venta. NULL solo se permite cuando todos los items son
         * lentes de sol, accesorios o servicios: la venta queda a consumidor final.
         */
        Long clienteId,

        /** Receta existente; si viene null se usa el bloque "receta" para crearla. */
        Long recetaId,

        SolicitudReceta receta,

        LocalDate fechaPrometida,

        @Size(max = 1000)
        String observaciones,

        boolean armazonPropio,

        @Min(value = 0, message = "El descuento no puede ser negativo")
        long descuentoClp,

        @NotNull(message = "La orden debe tener al menos un item")
        List<ItemSolicitud> items,

        /** Abono inicial, opcional en cotizacion y en confirmacion. */
        List<PagoSolicitud> pagos
) {

    public record ItemSolicitud(
            Long productoId,
            /** ARMAZON, CRISTAL_STOCK, CRISTAL_LABORATORIO, ACCESORIO, LENTE_SOL, SERVICIO */
            String tipo,
            String descripcion,
            Integer cantidad,
            Long precioUnitarioClp,
            Long costoUnitarioClp
    ) {
    }

    public record PagoSolicitud(
            @NotNull(message = "El medio de pago es obligatorio")
            MedioPago medioPago,
            @Min(value = 1, message = "El monto debe ser mayor a cero")
            long montoClp,
            @Size(max = 120)
            String referencia
    ) {
    }
}
