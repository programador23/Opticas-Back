package cl.opticas.api.usuarios;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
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
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ServicioUsuarios {

    private final UsuarioRepositorio usuarioRepositorio;
    private final OpticaRepositorio opticaRepositorio;
    private final ProfesionalRepositorio profesionalRepositorio;
    private final PasswordEncoder passwordEncoder;

    public ServicioUsuarios(UsuarioRepositorio usuarioRepositorio,
                            OpticaRepositorio opticaRepositorio,
                            ProfesionalRepositorio profesionalRepositorio,
                            PasswordEncoder passwordEncoder) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(Long opticaId) {
        Map<Long, String> profesionales = profesionalRepositorio
                .findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .collect(Collectors.toMap(Profesional::getId, Profesional::getNombre));
        return usuarioRepositorio.findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .map(usuario -> UsuarioDto.de(usuario,
                        usuario.getProfesionalId() == null
                                ? null
                                : profesionales.get(usuario.getProfesionalId())))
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
        exigirCupo(optica);
        Long profesionalId = validarProfesional(opticaId, solicitud.rol(),
                solicitud.profesionalId(), null);

        Usuario usuario = new Usuario();
        usuario.setOptica(optica);
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        usuario.setRol(solicitud.rol());
        usuario.setProfesionalId(profesionalId);
        usuario.setActivo(true);
        return UsuarioDto.de(usuarioRepositorio.save(usuario),
                nombreProfesional(opticaId, profesionalId));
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
        // Reactivar un usuario consume cupo igual que crearlo.
        if (solicitud.activo() && !usuario.isActivo()) {
            Optica optica = opticaRepositorio.findById(opticaId)
                    .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
            exigirCupo(optica);
        }
        Long profesionalId = validarProfesional(opticaId, solicitud.rol(),
                solicitud.profesionalId(), id);
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setRol(solicitud.rol());
        usuario.setProfesionalId(profesionalId);
        usuario.setActivo(solicitud.activo());
        return UsuarioDto.de(usuarioRepositorio.save(usuario),
                nombreProfesional(opticaId, profesionalId));
    }

    /**
     * Un TECNOLOGO o un ADMIN_OPTICA pueden ser profesionales de agenda. Es el
     * caso de la optica atendida por una sola persona: el dueno administra y
     * atiende, y la ficha debe quedar firmada por quien efectuo la prestacion
     * (Decreto 41/2012). Los demas roles no llevan profesional.
     */
    private Long validarProfesional(Long opticaId, String rol, Long profesionalId,
                                    Long usuarioId) {
        if (!"TECNOLOGO".equals(rol) && !"ADMIN_OPTICA".equals(rol)) {
            return null;
        }
        if (profesionalId == null) {
            if ("TECNOLOGO".equals(rol)) {
                throw ApiException.solicitudInvalida(
                        "Debe indicar el profesional asociado al tecnologo");
            }
            return null;
        }
        Profesional profesional = profesionalRepositorio
                .findByIdAndOpticaId(profesionalId, opticaId)
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "El profesional indicado no pertenece a la optica"));
        if (!profesional.isActivo()) {
            throw ApiException.solicitudInvalida("El profesional indicado esta inactivo");
        }
        usuarioRepositorio.findByProfesionalId(profesionalId)
                .filter(otro -> !otro.getId().equals(usuarioId))
                .ifPresent(otro -> {
                    throw ApiException.conflicto(
                            "El profesional ya tiene un usuario asociado: " + otro.getEmail());
                });
        return profesionalId;
    }

    private String nombreProfesional(Long opticaId, Long profesionalId) {
        if (profesionalId == null) return null;
        return profesionalRepositorio.findByIdAndOpticaId(profesionalId, opticaId)
                .map(Profesional::getNombre)
                .orElse(null);
    }

    @Transactional
    public UsuarioDto cambiarPassword(Long id, Long opticaId, SolicitudCambioPassword solicitud) {
        Usuario usuario = buscarEntidad(id, opticaId);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        return UsuarioDto.de(usuarioRepositorio.save(usuario),
                nombreProfesional(opticaId, usuario.getProfesionalId()));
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

    /**
     * Verifica que la optica tenga cupo para un usuario activo mas. El tope lo
     * fija el plan contratado; nulo significa ilimitado.
     */
    private void exigirCupo(Optica optica) {
        Integer tope = optica.getMaxUsuarios();
        if (tope == null) {
            return;
        }
        long activos = usuarioRepositorio.countByOpticaIdAndActivoTrue(optica.getId());
        if (activos >= tope) {
            throw ApiException.conflicto(
                    "La optica alcanzo el limite de " + tope + " usuarios activos de su plan. "
                            + "Desactive un usuario o cambie de plan para agregar otro.");
        }
    }

    /** Estado del cupo de usuarios, para que el frontend muestre el contador. */
    @Transactional(readOnly = true)
    public LimiteUsuarios limite(Long opticaId) {
        Optica optica = opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        long activos = usuarioRepositorio.countByOpticaIdAndActivoTrue(opticaId);
        Integer tope = optica.getMaxUsuarios();
        return new LimiteUsuarios((int) activos, tope, tope == null || activos < tope);
    }

    public record LimiteUsuarios(int usados, Integer maximo, boolean puedeAgregar) {
    }
}
