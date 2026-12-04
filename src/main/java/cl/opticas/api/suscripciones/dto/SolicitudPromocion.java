package cl.opticas.api.suscripciones.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Alta o edicion de una promocion. Solo la usa el master. */
public record SolicitudPromocion(
        @NotBlank(message = "El codigo de la promocion es obligatorio")
        @Pattern(regexp = "^[A-Z0-9_]{3,30}$",
                message = "El codigo debe tener entre 3 y 30 caracteres en mayusculas, numeros o guion bajo")
        String codigo,

        @NotBlank(message = "El nombre de la promocion es obligatorio")
        @Size(max = 80)
        String nombre,

        @Size(max = 300)
        String descripcion,

        /** Nulo significa que aplica a todos los planes. */
        Long planId,

        @NotNull(message = "Debe indicar el tipo de promocion")
        @Pattern(regexp = "PORCENTAJE|MONTO_FIJO",
                message = "El tipo debe ser PORCENTAJE o MONTO_FIJO")
        String tipo,

        @Min(value = 1, message = "El valor de la promocion debe ser mayor a cero")
        long valor,

        @NotNull(message = "Debe indicar el inicio de la promocion")
        LocalDate vigenteDesde,

        @NotNull(message = "Debe indicar el fin de la promocion")
        LocalDate vigenteHasta,

        boolean activo
) {
}
