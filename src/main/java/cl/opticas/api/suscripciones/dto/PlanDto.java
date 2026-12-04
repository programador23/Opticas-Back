package cl.opticas.api.suscripciones.dto;

import cl.opticas.api.suscripciones.Plan;

/** Plan comercial expuesto al publico. */
public record PlanDto(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        long precioMensualClp,
        long precioAnualClp,
        Integer maxUsuarios,
        boolean destacado
) {
    public static PlanDto de(Plan plan) {
        return new PlanDto(
                plan.getId(),
                plan.getCodigo(),
                plan.getNombre(),
                plan.getDescripcion(),
                plan.getPrecioMensualClp(),
                plan.getPrecioAnualClp(),
                plan.getMaxUsuarios(),
                plan.isDestacado()
        );
    }
}
