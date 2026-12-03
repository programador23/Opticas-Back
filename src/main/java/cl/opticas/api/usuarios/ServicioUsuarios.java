package cl.opticas.api.usuarios;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.usuarios.dto.SolicitudActualizacionUsuario;
import cl.opticas.api.usuarios.dto.SolicitudCambioPassword;
import cl.opticas.api.usuarios.dto.SolicitudUsuario;
import cl.opticas.api.usuarios.dto.UsuarioDto;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ServicioUsuarios {

    private final UsuarioRepositorio usuarioRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final PasswordEncoder passwordEncoder;

    public ServicioUsuarios(UsuarioRepositorio usuarioRepositorio,
                            OpticaRepositorio opticaRepositorio,
                            PasswordEncoder passwordEncoder) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(Long opticaId) {
        return usuarioRepositorio.findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .map(UsuarioDto::de)
                .toList();
    }

    @Transactional
    public UsuarioDto crear(Long opticaId, SolicitudUsuario solicitud) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        String email = solicitud.email().trim().toLowerCase();
        if (usuarioRepositorio.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflicto("Ya existe un usuario con el correo " + email);
        }

        Usuario usuario = new Usuario();
        usuario.setOptica(optica);
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        usuario.setRol(solicitud.rol());
        usuario.setActivo(true);
        return UsuarioDto.de(usuarioRepositorio.save(usuario));
    }

    @Transactional
    public UsuarioDto actualizar(Long id, Long opticaId, SolicitudActualizacionUsuario solicitud) {
        Usuario usuario = buscarEntidad(id, opticaId);
        String email = solicitud.email().trim().toLowerCase();
        if (!email.equals(usuario.getEmail())) {
            usuarioRepositorio.findByEmailIgnoreCase(email).ifPresent(existente -> {
                throw ApiException.conflicto("Ya existe un usuario con el correo " + email);
            });
        }
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setRol(solicitud.rol());
        usuario.setActivo(solicitud.activo());
        return UsuarioDto.de(usuarioRepositorio.save(usuario));
    }

    @Transactional
    public UsuarioDto cambiarPassword(Long id, Long opticaId, SolicitudCambioPassword solicitud) {
        Usuario usuario = buscarEntidad(id, opticaId);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        return UsuarioDto.de(usuarioRepositorio.save(usuario));
    }

    /**
     * Elimina un usuario de la optica. Se rechaza el borrado cuando la optica
     * quedaria sin ningun administrador activo o cuando el usuario tiene
     * registros historicos (recetas anuladas, ordenes, pagos) que lo referencian.
     */
    @Transactional
    public void eliminar(Long id, Long opticaId, Long usuarioSolicitanteId) {
        Usuario usuario = buscarEntidad(id, opticaId);
        if (usuario.getId().equals(usuarioSolicitanteId)) {
            throw ApiException.conflicto("No puede eliminar su propio usuario");
        }
        if ("ADMIN_OPTICA".equals(usuario.getRol()) && usuario.isActivo()
                && usuarioRepositorio.countByOpticaIdAndRolAndActivoTrue(opticaId, "ADMIN_OPTICA") <= 1) {
            throw ApiException.conflicto(
                    "La optica debe conservar al menos un administrador activo. "
                            + "Asigne el rol a otro usuario antes de eliminar a este.");
        }
        if (usuarioRepositorio.contarReferenciasHistoricas(id) > 0) {
            throw ApiException.conflicto(
                    "El usuario tiene registros historicos (recetas, ordenes o pagos). "
                            + "Desactivelo en lugar de eliminarlo para conservar la trazabilidad.");
        }
        usuarioRepositorio.delete(usuario);
    }

    private Usuario buscarEntidad(Long id, Long opticaId) {
        return usuarioRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Usuario no encontrado"));
    }
}
