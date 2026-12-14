package cl.opticas.api.suscripciones.dto;

import cl.opticas.api.suscripciones.Plan;

import java.time.LocalDate;

/** Plan comercial expuesto al publico. */
public record PlanDto(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        long precioMensualClp,
        long precioAnualClp,
        boolean permanente,
        Long precioPermanenteClp,
        Integer maxUsuarios,
        boolean destacado,
        int orden,
        boolean activo,
        Long ofertaMensualClp,
        Long ofertaAnualClp,
        LocalDate ofertaHasta,
        boolean ofertaVigente
) {
    public static PlanDto de(Plan plan) {
        return de(plan, LocalDate.now());
    }

    public static PlanDto de(Plan plan, LocalDate hoy) {
        boolean ofertaVigente = (plan.getOfertaMensualClp() != null
                || plan.getOfertaAnualClp() != null)
                && (plan.getOfertaHasta() == null || !hoy.isAfter(plan.getOfertaHasta()));
        return new PlanDto(
                plan.getId(),
                plan.getCodigo(),
                plan.getNombre(),
                plan.getDescripcion(),
                plan.getPrecioMensualClp(),
                plan.getPrecioAnualClp(),
                plan.isPermanente(),
                plan.getPrecioPermanenteClp(),
                plan.getMaxUsuarios(),
                plan.isDestacado(),
                plan.getOrden(),
                plan.isActivo(),
                plan.getOfertaMensualClp(),
                plan.getOfertaAnualClp(),
                plan.getOfertaHasta(),
                ofertaVigente
        );
    }
}
