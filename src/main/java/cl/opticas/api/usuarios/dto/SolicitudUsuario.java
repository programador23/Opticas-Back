package cl.opticas.api.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Alta de un usuario dentro de una optica. Solo la usa el administrador master. */
public record SolicitudUsuario(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120)
        String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato valido")
        @Size(max = 150)
        String email,

        @NotBlank(message = "La contrasena es obligatoria")
        @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres")
        String password,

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

        /**
         * Sucursal donde opera el usuario. Nulo = casa matriz. El admin y el
         * master pueden cambiarla en cualquier momento desde el selector.
         */
        Long sucursalId
) {

    /** Compatibilidad con las llamadas que aun no indican sucursal. */
    public SolicitudUsuario(String nombre, String email, String password, String rol,
                            Long profesionalId, Boolean atiende) {
        this(nombre, email, password, rol, profesionalId, atiende, null);
    }
}
