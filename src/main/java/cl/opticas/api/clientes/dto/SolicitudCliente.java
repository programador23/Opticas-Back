package cl.opticas.api.clientes.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Alta o edicion rapida de cliente desde el meson. */
public record SolicitudCliente(
        @NotBlank(message = "El RUT es obligatorio")
        String rut,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 150)
        String nombreCompleto,

        @Size(max = 30)
        String telefonoWhatsapp,

        @Email(message = "El correo no tiene un formato valido")
        @Size(max = 150)
        String email,

        String notas
) {
}
