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
        return actual().getOpticaId();
    }

    public Long usuarioId() {
        return actual().getId();
    }

    public void exigirAdmin() {
        if (!actual().esAdmin()) {
            throw ApiException.prohibido("Esta operacion requiere rol ADMIN_OPTICA");
        }
    }
}
