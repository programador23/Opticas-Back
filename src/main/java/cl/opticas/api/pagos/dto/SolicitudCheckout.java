package cl.opticas.api.pagos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Solicitud de checkout para pagar o renovar una suscripcion. */
public record SolicitudCheckout(
        @NotBlank(message = "Debe indicar el plan")
        String planCodigo,

        /**
         * Ciclo de cobro. En planes permanentes puede omitirse: el backend
         * deduce PERMANENTE del plan.
         */
        @Pattern(regexp = "MENSUAL|ANUAL|PERMANENTE",
                message = "El ciclo debe ser MENSUAL, ANUAL o PERMANENTE")
        String ciclo
) {
}