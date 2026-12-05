package cl.opticas.api.suscripciones.dto;

import cl.opticas.api.suscripciones.PlanHistorial;

import java.time.LocalDateTime;

/** Cambio registrado sobre un plan comercial. */
public record PlanHistorialDto(
        Long id,
        Long planId,
        String campo,
        String valorAnterior,
        String valorNuevo,
        Long usuarioId,
        LocalDateTime creadaEn
) {
    public static PlanHistorialDto de(PlanHistorial historial) {
        return new PlanHistorialDto(
                historial.getId(),
                historial.getPlanId(),
                historial.getCampo(),
                historial.getValorAnterior(),
                historial.getValorNuevo(),
                historial.getUsuarioId(),
                historial.getCreadaEn()
        );
    }
}
