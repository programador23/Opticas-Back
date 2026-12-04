package cl.opticas.api.suscripciones.dto;

import cl.opticas.api.suscripciones.Suscripcion;

import java.time.LocalDate;

/** Estado de la suscripcion de una optica. */
public record SuscripcionDto(
        Long id,
        Long opticaId,
        String planCodigo,
        String planNombre,
        String ciclo,
        String estado,
        LocalDate inicio,
        LocalDate fin,
        long montoClp,
        long diasRestantes,
        boolean vigente
) {
    public static SuscripcionDto de(Suscripcion suscripcion, String planCodigo, String planNombre,
                                     LocalDate hoy) {
        long dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, suscripcion.getFin());
        return new SuscripcionDto(
                suscripcion.getId(),
                suscripcion.getOpticaId(),
                planCodigo,
                planNombre,
                suscripcion.getCiclo().name(),
                suscripcion.getEstado().name(),
                suscripcion.getInicio(),
                suscripcion.getFin(),
                suscripcion.getMontoClp(),
                Math.max(dias, 0),
                suscripcion.vigente(hoy)
        );
    }
}
