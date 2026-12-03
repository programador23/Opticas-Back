package cl.opticas.api.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cambio de contrasena de un usuario por parte del administrador master. */
public record SolicitudCambioPassword(
        @NotBlank(message = "La contrasena es obligatoria")
        @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres")
        String password
) {
}
