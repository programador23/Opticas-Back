package cl.opticas.api.usuarios;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.sucursales.Sucursal;
import cl.opticas.api.sucursales.SucursalRepositorio;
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
    private final SucursalRepositorio sucursalRepositorio;

    /**
     * La sucursal debe existir y pertenecer a la optica. Nulo significa casa
     * matriz, que se resuelve al operar.
     */
    private Long validarSucursal(Long opticaId, Long sucursalId) {
        if (sucursalId == null) return null;
        Sucursal sucursal = sucursalRepositorio.findById(sucursalId)
                .orElseThrow(() -> ApiException.solicitudInvalida("Sucursal no encontrada"));
        if (!sucursal.getOpticaId().equals(opticaId)) {
            throw ApiException.solicitudInvalida(
                    "La sucursal no pertenece a esta optica");
        }
        return sucursalId;
    }

    public ServicioUsuarios(UsuarioRepositorio usuarioRepositorio,
                            OpticaRepositorio opticaRepositorio,
                            ProfesionalRepositorio profesionalRepositorio,
                            PasswordEncoder passwordEncoder,
                            SucursalRepositorio sucursalRepositorio) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.opticaRepositorio = opticaRepositorio;
        this.profesionalRepositorio = profesionalRepositorio;
        this.passwordEncoder = passwordEncoder;
        this.sucursalRepositorio = sucursalRepositorio;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(Long opticaId) {
        Map<Long, Profesional> profesionales = profesionalRepositorio
                .findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .filter(profesional -> profesional.getUsuarioId() != null)
                .collect(Collectors.toMap(Profesional::getUsuarioId, profesional -> profesional));
        Long original = usuarioRepositorio.administradorOriginal(opticaId);
        return usuarioRepositorio.findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .map(usuario -> {
                    Profesional profesional = profesionales.get(usuario.getId());
                    return UsuarioDto.de(usuario,
                            profesional == null ? null : profesional.getId(),
                            profesional == null ? null : profesional.getNombre(),
                            usuario.getId().equals(original));
                })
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
        validarRolConProfesional(solicitud.rol(), solicitud.profesionalId(), solicitud.atiende());

        Usuario usuario = new Usuario();
        usuario.setOptica(optica);
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        usuario.setRol(solicitud.rol());
        usuario.setActivo(true);
        usuario.setSucursalId(validarSucursal(opticaId, solicitud.sucursalId()));
        Usuario guardado = usuarioRepositorio.save(usuario);
        Profesional profesional = vincularProfesional(opticaId, guardado, solicitud.rol(),
                solicitud.profesionalId(), solicitud.atiende());
        return UsuarioDto.de(guardado,
                profesional == null ? null : profesional.getId(),
                profesional == null ? null : profesional.getNombre());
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
        validarRolConProfesional(solicitud.rol(), solicitud.profesionalId(), solicitud.atiende());
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setRol(solicitud.rol());
        usuario.setActivo(solicitud.activo());
        usuario.setSucursalId(validarSucursal(opticaId, solicitud.sucursalId()));
        Usuario guardado = usuarioRepositorio.save(usuario);
        Profesional profesional = vincularProfesional(opticaId, guardado, solicitud.rol(),
                solicitud.profesionalId(), solicitud.atiende());
        return UsuarioDto.de(guardado,
                profesional == null ? null : profesional.getId(),
                profesional == null ? null : profesional.getNombre());
    }

    /**
     * Un TECNOLOGO siempre atiende; un ADMIN_OPTICA puede atender cuando la
     * optica es de una sola persona. Los demas roles no llevan profesional.
     */
    private void validarRolConProfesional(String rol, Long profesionalId, Boolean atiende) {
        boolean atiendePacientes = Boolean.TRUE.equals(atiende)
                || "TECNOLOGO".equals(rol)
                || profesionalId != null;
        if ("TECNOLOGO".equals(rol) && !atiendePacientes) {
            throw ApiException.solicitudInvalida(
                    "El tecnologo debe atender pacientes");
        }
        if (!"TECNOLOGO".equals(rol) && !"ADMIN_OPTICA".equals(rol) && atiendePacientes) {
            throw ApiException.solicitudInvalida(
                    "Solo el tecnologo y el administrador pueden atender pacientes");
        }
    }

    /**
     * Deja el vinculo profesional-usuario en el estado pedido. El profesional
     * se crea si el usuario atiende y todavia no tiene uno, y se desvincula
     * (queda externo) cuando el usuario deja de atender.
     */
    private Profesional vincularProfesional(Long opticaId, Usuario usuario, String rol,
                                            Long profesionalId, Boolean atiende) {
        boolean atiendePacientes = Boolean.TRUE.equals(atiende)
                || "TECNOLOGO".equals(rol)
                || profesionalId != null;
        Profesional actual = profesionalRepositorio.findByUsuarioId(usuario.getId()).orElse(null);

        if (!atiendePacientes) {
            desvincular(actual);
            return null;
        }

        if (profesionalId == null) {
            // El profesional nace del usuario: mismo nombre, horario vacio.
            Profesional nuevo = new Profesional();
            nuevo.setOpticaId(opticaId);
            nuevo.setNombre(usuario.getNombre());
            nuevo.setDuracionMinutos(30);
            nuevo.setActivo(true);
            nuevo.setUsuarioId(usuario.getId());
            return profesionalRepositorio.save(nuevo);
        }

        Profesional profesional = profesionalRepositorio
                .findByIdAndOpticaId(profesionalId, opticaId)
                .orElseThrow(() -> ApiException.solicitudInvalida(
                        "El profesional indicado no pertenece a la optica"));
        if (!profesional.isActivo()) {
            throw ApiException.solicitudInvalida("El profesional indicado esta inactivo");
        }
        if (profesional.getUsuarioId() != null
                && !profesional.getUsuarioId().equals(usuario.getId())) {
            throw ApiException.conflicto("El profesional ya tiene un usuario asociado");
        }
        if (actual != null && !actual.getId().equals(profesional.getId())) {
            desvincular(actual);
        }
        profesional.setUsuarioId(usuario.getId());
        return profesionalRepositorio.save(profesional);
    }

    /**
     * Suelta el profesional del usuario. Si nunca atendio a nadie se borra:
     * un profesional sin usuario y sin historial solo ensucia la agenda. Si
     * tiene citas o fichas se conserva como externo para no perder la
     * trazabilidad clinica.
     */
    private void desvincular(Profesional profesional) {
        if (profesional == null) {
            return;
        }
        if (profesionalRepositorio.contarReferencias(profesional.getId()) == 0) {
            profesionalRepositorio.delete(profesional);
            return;
        }
        profesional.setUsuarioId(null);
        profesionalRepositorio.save(profesional);
    }

    @Transactional
    public UsuarioDto cambiarPassword(Long id, Long opticaId, SolicitudCambioPassword solicitud) {
        Usuario usuario = buscarEntidad(id, opticaId);
        usuario.setPasswordHash(passwordEncoder.encode(solicitud.password()));
        Usuario guardado = usuarioRepositorio.save(usuario);
        Profesional profesional = profesionalRepositorio.findByUsuarioId(guardado.getId())
                .orElse(null);
        return UsuarioDto.de(guardado,
                profesional == null ? null : profesional.getId(),
                profesional == null ? null : profesional.getNombre());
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
        if (usuario.getId().equals(usuarioRepositorio.administradorOriginal(opticaId))) {
            throw ApiException.conflicto(
                    "La cuenta que creo la optica no se puede eliminar. "
                            + "Transfiera el rol de administrador a otro usuario si necesita retirarla.");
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
        // El profesional nace del usuario: si nunca atendio a nadie se borra con
        // el. Si tiene citas o fichas, se conserva como externo para no perder
        // la trazabilidad clinica.
        desvincular(profesionalRepositorio.findByUsuarioId(id).orElse(null));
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
