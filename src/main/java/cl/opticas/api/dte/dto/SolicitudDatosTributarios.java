package cl.opticas.api.dte.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos tributarios que la optica declara ante el SII. */
public record SolicitudDatosTributarios(
        @NotBlank(message = "La razon social es obligatoria")
        @Size(max = 150)
        String razonSocial,

        @NotBlank(message = "El giro del SII es obligatorio")
        @Size(max = 200)
        String giroSii,

        @NotNull(message = "El codigo de actividad economica es obligatorio")
        @Min(value = 1, message = "El acteco debe ser un numero positivo")
        Integer acteco,

        @Min(value = 1, message = "El codigo de sucursal debe ser al menos 1")
        Integer codigoSucursal,

        @NotBlank(message = "La direccion es obligatoria")
        @Size(max = 250)
        String direccion,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        Boolean boletasCertificadas,

        Boolean boletasHabilitadas,

        /**
         * Imprime comprobante de venta no fiscal. Excluyente con
         * {@code boletasHabilitadas}: activar uno apaga el otro.
         */
        Boolean comprobanteHabilitado
) {
}
