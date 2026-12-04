package cl.opticas.api.pagos.dto;

import cl.opticas.api.pagos.PagoSuscripcion;

import java.time.LocalDateTime;

/** Estado de un cobro de suscripcion. */
public record PagoDto(
        Long id,
        Long opticaId,
        Long suscripcionId,
        String planCodigo,
        String planNombre,
        String ciclo,
        long montoClp,
        long descuentoClp,
        String estado,
        String proveedor,
        String urlCheckout,
        boolean simulado,
        LocalDateTime creadoEn,
        LocalDateTime pagadoEn
) {
    public static PagoDto de(PagoSuscripcion pago, String planCodigo, String planNombre) {
        return new PagoDto(
                pago.getId(),
                pago.getOpticaId(),
                pago.getSuscripcionId(),
                planCodigo,
                planNombre,
                pago.getCiclo().name(),
                pago.getMontoClp(),
                pago.getDescuentoClp(),
                pago.getEstado().name(),
                pago.getProveedor(),
                pago.getUrlCheckout(),
                pago.getPreferenciaId() != null && pago.getPreferenciaId().startsWith("SIM-"),
                pago.getCreadoEn(),
                pago.getPagadoEn()
        );
    }
}
