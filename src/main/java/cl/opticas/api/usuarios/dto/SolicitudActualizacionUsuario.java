package cl.opticas.api.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Actualizacion de los datos de un usuario (sin contrasena). */
public record SolicitudActualizacionUsuario(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120)
        String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato valido")
        @Size(max = 150)
        String email,

        @NotBlank(message = "El rol es obligatorio")
        @Pattern(regexp = "ADMIN_OPTICA|VENDEDOR|TECNOLOGO",
                message = "El rol debe ser ADMIN_OPTICA, VENDEDOR o TECNOLOGO")
        String rol,

        /**
         * Profesional de agenda existente al que se vincula el usuario. Si se
         * omite y el usuario atiende, se crea uno nuevo con su nombre.
         */
        Long profesionalId,

        /**
         * Indica si el usuario atiende pacientes. Obligatorio para TECNOLOGO;
         * opcional para ADMIN_OPTICA (optica atendida por una sola persona).
         */
        Boolean atiende,

        boolean activo
) {
}
