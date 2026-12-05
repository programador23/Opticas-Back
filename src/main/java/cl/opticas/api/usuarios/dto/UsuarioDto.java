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
        LocalDateTime creadoEn
) {
    public static UsuarioDto de(Usuario usuario) {
        return de(usuario, null, null);
    }

    public static UsuarioDto de(Usuario usuario, Long profesionalId, String profesionalNombre) {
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
                usuario.getCreadoEn()
        );
    }
}
