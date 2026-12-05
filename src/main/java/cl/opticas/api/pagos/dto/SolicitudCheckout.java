package cl.opticas.api.pagos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Solicitud de checkout para pagar o renovar una suscripcion. */
public record SolicitudCheckout(
        @NotBlank(message = "Debe indicar el plan")
        String planCodigo,

        @NotBlank(message = "Debe indicar el ciclo")
        @Pattern(regexp = "MENSUAL|ANUAL", message = "El ciclo debe ser MENSUAL o ANUAL")
        String ciclo
) {
}
