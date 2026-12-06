package cl.opticas.api.opticas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Alta de una optica junto con su primer administrador. Solo la usa el
 * administrador master.
 */
public record SolicitudOptica(
        @NotBlank(message = "El nombre de la optica es obligatorio")
        @Size(max = 150)
        String nombre,

        @NotBlank(message = "El RUT de la empresa es obligatorio")
        String rutEmpresa,

        @NotBlank(message = "La direccion es obligatoria")
        @Size(max = 250)
        String direccion,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        @Size(max = 30)
        String telefono,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB")
        String colorMarca,

        @NotBlank(message = "El nombre del administrador es obligatorio")
        @Size(max = 120)
        String administradorNombre,

        @Email(message = "El correo del administrador no tiene un formato valido")
        @Size(max = 150)
        String administradorEmail,

        @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres")
        String administradorPassword,

        /**
         * ID token de Google. Si viene, la cuenta se crea vinculada a Google y
         * la contrasena es opcional: el administrador entra con su cuenta de
         * Google en vez de una clave local.
         */
        String googleIdToken
) {
}
