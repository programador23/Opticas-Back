package cl.opticas.api.opticas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos que el administrador de la optica edita en "Mi optica".
 *
 * <p>No incluye RUT ni estado de la suscripcion: esos los administra el
 * master, porque cambiarlos altera el contrato y la facturacion.
 */
public record SolicitudMiOptica(
        @NotBlank(message = "El nombre de la optica es obligatorio")
        @Size(max = 150)
        String nombre,

        @Size(max = 200)
        String razonSocial,

        @Size(max = 200)
        String giro,

        @NotBlank(message = "La direccion es obligatoria")
        @Size(max = 250)
        String direccion,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        @Size(max = 100)
        String region,

        @Size(max = 30)
        String telefono,

        @Email(message = "El correo de contacto no tiene un formato valido")
        @Size(max = 150)
        String emailContacto,

        @Size(max = 200)
        String sitioWeb,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB")
        String colorMarca,

        @Size(max = 300)
        String pieDocumento,

        @Size(max = 500)
        String mensajeReceta,

        @Min(value = 1, message = "Los dias de alerta deben ser al menos 1")
        @Max(value = 365, message = "Los dias de alerta no pueden superar 365")
        Integer diasAlertaStock,

        @Pattern(regexp = "^([01][0-9]|2[0-3]):[0-5][0-9]$", message = "La hora debe tener el formato HH:mm")
        String horaApertura,

        @Pattern(regexp = "^([01][0-9]|2[0-3]):[0-5][0-9]$", message = "La hora debe tener el formato HH:mm")
        String horaCierre
) {
}
