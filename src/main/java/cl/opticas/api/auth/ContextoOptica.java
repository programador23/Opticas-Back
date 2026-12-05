package cl.opticas.api.auth;

import cl.opticas.api.comun.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resuelve el tenant (opticaId) y el usuario actual desde el SecurityContext.
 * Es la unica fuente valida de opticaId: nunca se acepta desde el cliente.
 */
@Component
public class ContextoOptica {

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
     * Id del profesional de agenda del tecnologo autenticado. Es la unica
     * fuente valida para filtrar sus citas: nunca se acepta desde el cliente.
     */
    public Long profesionalId() {
        UsuarioPrincipal principal = actual();
        if (principal.getProfesionalId() == null) {
            throw ApiException.prohibido("El usuario no tiene un profesional asociado");
        }
        return principal.getProfesionalId();
    }

    public void exigirMaster() {
        if (!actual().esMaster()) {
            throw ApiException.prohibido("Esta operacion requiere rol MASTER");
        }
    }
}
