package cl.opticas.api.suscripciones.dto;

import cl.opticas.api.suscripciones.Promocion;

import java.time.LocalDate;

/** Promocion expuesta al master. */
public record PromocionDto(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        Long planId,
        String tipo,
        long valor,
        LocalDate vigenteDesde,
        LocalDate vigenteHasta,
        boolean activo,
        boolean vigenteHoy
) {
    public static PromocionDto de(Promocion promocion, LocalDate hoy) {
        return new PromocionDto(
                promocion.getId(),
                promocion.getCodigo(),
                promocion.getNombre(),
                promocion.getDescripcion(),
                promocion.getPlanId(),
                promocion.getTipo().name(),
                promocion.getValor(),
                promocion.getVigenteDesde(),
                promocion.getVigenteHasta(),
                promocion.isActivo(),
                promocion.vigenteHoy(hoy)
        );
    }
}
