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
        /** Nulo en planes permanentes: la suscripcion no vence. */
        LocalDate fin,
        long montoClp,
        /** Nulo en planes permanentes: no hay dias por agotar. */
        Long diasRestantes,
        boolean vigente
) {
    public static SuscripcionDto de(Suscripcion suscripcion, String planCodigo, String planNombre,
                                     LocalDate hoy) {
        Long dias = suscripcion.getFin() == null
                ? null
                : Math.max(java.time.temporal.ChronoUnit.DAYS.between(hoy, suscripcion.getFin()), 0);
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
                dias,
                suscripcion.vigente(hoy)
        );
    }
}