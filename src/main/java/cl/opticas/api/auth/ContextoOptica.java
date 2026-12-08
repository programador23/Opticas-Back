package cl.opticas.api.auth;

import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.sucursales.Sucursal;
import cl.opticas.api.sucursales.SucursalRepositorio;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resuelve el tenant (opticaId) y el usuario actual desde el SecurityContext.
 * Es la unica fuente valida de opticaId: nunca se acepta desde el cliente.
 */
@Component
public class ContextoOptica {

    private final ProfesionalRepositorio profesionalRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;
    private final SucursalRepositorio sucursalRepositorio;

    public ContextoOptica(ProfesionalRepositorio profesionalRepositorio,
                          UsuarioRepositorio usuarioRepositorio,
                          SucursalRepositorio sucursalRepositorio) {
        this.profesionalRepositorio = profesionalRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
        this.sucursalRepositorio = sucursalRepositorio;
    }

    public UsuarioPrincipal actual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof UsuarioPrincipal principal)) {
            throw ApiException.prohibido("Sesion no valida");
        }
        return principal;
    }

    public Long opticaId() {
        Long opticaId = actual().getOpticaId();
        if (opticaId == null) {
            throw ApiException.solicitudInvalida(
                    "Seleccione una optica para operar como administrador master");
        }
        return opticaId;
    }

    public Long usuarioId() {
        return actual().getId();
    }

    public void exigirAdmin() {
        UsuarioPrincipal principal = actual();
        if (!principal.esAdmin() && !principal.esMaster()) {
            throw ApiException.prohibido("Esta operacion requiere rol ADMIN_OPTICA");
        }
    }

    /**
     * Permite al administrador de la optica y al tecnologo. Se usa en las
     * pantallas que ambos comparten: agenda y libro de recetas.
     */
    public void exigirOperador() {
        UsuarioPrincipal principal = actual();
        if (!principal.esAdmin() && !principal.esMaster() && !principal.esTecnologo()) {
            throw ApiException.prohibido("Esta operacion requiere rol ADMIN_OPTICA o TECNOLOGO");
        }
    }

    /**
     * Acceso de mostrador: administrador, tecnologo y vendedor. Cubre la
     * agenda y la consulta del libro de recetas. No habilita actos reservados
     * al profesional, como emitir o anular una receta.
     */
    public void exigirMostrador() {
        UsuarioPrincipal principal = actual();
        if (!principal.esAdmin() && !principal.esMaster() && !principal.esTecnologo()
                && !principal.esVendedor()) {
            throw ApiException.prohibido("Esta operacion requiere un usuario de la optica");
        }
    }

    /**
     * Acceso al contenido clinico. El master queda fuera a proposito: es
     * administrador de plataforma, no profesional de la salud, y la ficha
     * clinica es reservada (Ley 20.584 art. 13). Tampoco tiene base de
     * licitud para tratar datos sensibles de salud (Ley 21.719 art. 2 y
     * 14 quater sobre minimizacion).
     */
    public void exigirClinico() {
        UsuarioPrincipal principal = actual();
        if (!principal.esAdmin() && !principal.esTecnologo()) {
            throw ApiException.prohibido(
                    "La ficha clinica solo la consulta el personal que atiende al paciente");
        }
    }

    /**
     * Id del profesional de agenda del usuario autenticado. Se resuelve desde
     * la base (profesionales_agenda.usuario_id) y no desde el token: si el
     * administrador vincula o desvincula al usuario, el cambio aplica de
     * inmediato sin esperar a que caduque la sesion.
     */
    public Long profesionalId() {
        Long profesionalId = profesionalIdOpcional();
        if (profesionalId == null) {
            throw ApiException.prohibido("El usuario no tiene un profesional asociado");
        }
        return profesionalId;
    }

    /** Profesional del usuario actual, o nulo si no atiende pacientes. */
    public Long profesionalIdOpcional() {
        return profesionalRepositorio.findByUsuarioId(actual().getId())
                .map(profesional -> profesional.getId())
                .orElse(null);
    }

    public void exigirMaster() {
        if (!actual().esMaster()) {
            throw ApiException.prohibido("Esta operacion requiere rol MASTER");
        }
    }

    /**
     * Sucursal activa del usuario. Se resuelve desde la base y no desde el
     * token: si el administrador cambia la sucursal del usuario, el cambio
     * aplica de inmediato.
     *
     * <p>Si el usuario no tiene sucursal asignada se usa la casa matriz, que
     * es el comportamiento historico: antes de multi-sucursal todo apuntaba
     * a la optica.
     */
    public Long sucursalId() {
        Long opticaId = opticaId();
        // El admin y el master eligen sucursal: la eleccion viaja en el token.
        Long elegida = actual().getSucursalId();
        if (elegida != null) {
            return elegida;
        }
        Long asignada = usuarioRepositorio.findById(actual().getId())
                .map(Usuario::getSucursalId)
                .orElse(null);
        if (asignada != null) {
            return asignada;
        }
        return sucursalRepositorio.findByOpticaIdAndEsMatrizTrue(opticaId)
                .map(Sucursal::getId)
                .orElseThrow(() -> ApiException.noEncontrado(
                        "La optica no tiene casa matriz. Contacte al administrador."));
    }
}
