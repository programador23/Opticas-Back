package cl.opticas.api.suscripciones.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Alta o edicion de un plan comercial. Solo la usa el master. */
public record SolicitudPlan(
        @NotBlank(message = "El codigo del plan es obligatorio")
        @Pattern(regexp = "^[A-Z0-9_]{3,30}$",
                message = "El codigo debe tener entre 3 y 30 caracteres en mayusculas, numeros o guion bajo")
        String codigo,

        @NotBlank(message = "El nombre del plan es obligatorio")
        @Size(max = 80)
        String nombre,

        @Size(max = 300)
        String descripcion,

        @Min(value = 0, message = "El precio mensual no puede ser negativo")
        long precioMensualClp,

        @Min(value = 0, message = "El precio anual no puede ser negativo")
        long precioAnualClp,

        /** Plan de pago unico: se cobra una vez y no vence. */
        boolean permanente,

        /** Precio unico del plan permanente. Solo se usa si permanente es true. */
        @Min(value = 0, message = "El precio permanente no puede ser negativo")
        Long precioPermanenteClp,

        /** Nulo significa usuarios ilimitados. */
        @Min(value = 1, message = "El maximo de usuarios debe ser al menos 1")
        Integer maxUsuarios,

        /** Nulo significa sucursales ilimitadas. */
        @Min(value = 1, message = "El maximo de sucursales debe ser al menos 1")
        Integer maxSucursales,

        /** Precio mensual por cada sucursal extra. Solo aplica a planes no permanentes. */
        @Min(value = 0, message = "El precio por sucursal extra no puede ser negativo")
        Long precioSucursalExtraClp,

        boolean destacado,

        int orden,

        boolean activo,

        @Min(value = 0, message = "La oferta mensual no puede ser negativa")
        Long ofertaMensualClp,

        @Min(value = 0, message = "La oferta anual no puede ser negativa")
        Long ofertaAnualClp,

        LocalDate ofertaHasta
) {
}
