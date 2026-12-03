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
        LocalDateTime creadoEn
) {
    public static UsuarioDto de(Usuario usuario) {
        return new UsuarioDto(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol(),
                usuario.isActivo(),
                usuario.getOptica() == null ? null : usuario.getOptica().getId(),
                usuario.getOptica() == null ? null : usuario.getOptica().getNombre(),
                usuario.getCreadoEn()
        );
    }
}
