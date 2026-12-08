package cl.opticas.api.usuarios.dto;

import cl.opticas.api.usuarios.Usuario;

import java.time.LocalDateTime;

public record UsuarioDto(
        Long id,
        String nombre,
        String email,
        String rol,
        boolean activo,
        Long opticaId,
        String opticaNombre,
        Long profesionalId,
        String profesionalNombre,
        /** Sucursal donde opera. Nulo = casa matriz. */
        Long sucursalId,
        /** Cuenta que creo la optica: no se puede eliminar. */
        boolean administradorOriginal,
        LocalDateTime creadoEn
) {
    public static UsuarioDto de(Usuario usuario) {
        return de(usuario, null, null, false);
    }

    public static UsuarioDto de(Usuario usuario, Long profesionalId, String profesionalNombre) {
        return de(usuario, profesionalId, profesionalNombre, false);
    }

    public static UsuarioDto de(Usuario usuario, Long profesionalId, String profesionalNombre,
                                boolean administradorOriginal) {
        return new UsuarioDto(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.isActivo(),
                usuario.getOptica() == null ? null : usuario.getOptica().getId(),
                usuario.getOptica() == null ? null : usuario.getOptica().getNombre(),
                profesionalId,
                profesionalNombre,
                usuario.getSucursalId(),
                administradorOriginal,
                usuario.getCreadoEn()
        );
    }
}
