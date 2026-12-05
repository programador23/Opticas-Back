package cl.opticas.api.auditoria;

import cl.opticas.api.auth.ServicioAutenticacion;
import cl.opticas.api.auth.UsuarioPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra accesos a datos personales. Nunca propaga errores: una falla de
 * auditoria no debe tumbar la operacion de negocio.
 */
@Service
public class ServicioAuditoria {

    private static final Logger log = LoggerFactory.getLogger(ServicioAuditoria.class);

    private final AuditoriaRepositorio repositorio;

    public ServicioAuditoria(AuditoriaRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * REQUIRES_NEW para que un rollback del negocio no se lleve el registro.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(RecursoAuditado recurso, int estadoHttp, HttpServletRequest request) {
        try {
            UsuarioPrincipal principal = principalActual();

            AuditoriaAcceso fila = new AuditoriaAcceso();
            fila.setOpticaId(principal == null ? null : principal.getOpticaId());
            fila.setOpticaNombre(principal == null ? null : principal.getOpticaNombre());
            fila.setUsuarioId(principal == null ? null : principal.getId());
            fila.setUsuarioEmail(principal == null ? "anonimo" : principal.getEmail());
            fila.setUsuarioRol(principal == null ? "ANONIMO" : principal.getRol());
            fila.setRecurso(recurso.nombre());
            fila.setRecursoId(recurso.id());
            fila.setAccion(recurso.accion());
            fila.setResultado(estadoHttp < 400 ? "OK" : "DENEGADO");
            fila.setIp(ipDe(request));
            fila.setAgente(agenteDe(request.getHeader("User-Agent")));
            repositorio.save(fila);
        } catch (Exception ex) {
            log.error("No se pudo registrar la auditoria de {}", recurso.nombre(), ex);
        }
    }

    /** Registra un intento rechazado por falta de permisos. */
    public void registrarDenegado(HttpServletRequest request, String motivo) {
        RecursoAuditado recurso = RecursoAuditado.deducir(request);
        if (recurso == null) {
            recurso = new RecursoAuditado("desconocido", null, "ACCEDER");
        }
        registrar(recurso, 403, request);
        log.warn("Acceso denegado a {} {}: {}", request.getMethod(), request.getRequestURI(), motivo);
    }

    /** Registra el resultado de un intento de login, exitoso o no. */
    public void registrarLogin(String email, boolean exitoso, HttpServletRequest request) {
        registrarLogin(email, exitoso, null, request);
    }

    /**
     * Variante para el login exitoso: el SecurityContext todavia no existe
     * cuando se autentica, asi que los datos del usuario se pasan explicitos.
     */
    public void registrarLogin(String email, boolean exitoso,
                               ServicioAutenticacion.DatosSesion sesion,
                               HttpServletRequest request) {
        try {
            AuditoriaAcceso fila = new AuditoriaAcceso();
            if (exitoso && sesion != null) {
                fila.setOpticaId(sesion.opticaId());
                fila.setOpticaNombre(sesion.opticaNombre());
                fila.setUsuarioId(sesion.usuarioId());
                fila.setUsuarioRol(sesion.rol());
            } else {
                fila.setUsuarioRol("ANONIMO");
            }
            fila.setUsuarioEmail(email == null ? "anonimo" : email);
            fila.setRecurso("sesion");
            fila.setAccion("LOGIN");
            fila.setResultado(exitoso ? "OK" : "DENEGADO");
            fila.setIp(ipDe(request));
            fila.setAgente(agenteDe(request.getHeader("User-Agent")));
            repositorio.save(fila);
        } catch (Exception ex) {
            log.error("No se pudo registrar el intento de login", ex);
        }
    }

    /**
     * Ancla el hash de una ficha firmada en el registro append-only. Aunque
     * alguien altere la fila de la atencion y recalcule su hash, el original
     * queda aqui y no puede modificarse.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarFirma(Long atencionId, String hash, java.time.LocalDateTime firmadoEn) {
        try {
            UsuarioPrincipal principal = principalActual();

            AuditoriaAcceso fila = new AuditoriaAcceso();
            fila.setOpticaId(principal == null ? null : principal.getOpticaId());
            fila.setOpticaNombre(principal == null ? null : principal.getOpticaNombre());
            fila.setUsuarioId(principal == null ? null : principal.getId());
            fila.setUsuarioEmail(principal == null ? "anonimo" : principal.getEmail());
            fila.setUsuarioRol(principal == null ? "ANONIMO" : principal.getRol());
            fila.setRecurso("atenciones");
            fila.setRecursoId(atencionId);
            fila.setAccion("FIRMAR");
            fila.setResultado("OK");
            fila.setHashEvidencia(hash);
            fila.setOcurridoEn(firmadoEn == null ? java.time.LocalDateTime.now() : firmadoEn);
            repositorio.save(fila);
        } catch (Exception ex) {
            log.error("No se pudo anclar la firma de la atencion {}", atencionId, ex);
        }
    }

    private UsuarioPrincipal principalActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof UsuarioPrincipal principal)) {
            return null;
        }
        return principal;
    }

    /** Respeta X-Forwarded-For porque en Cloud Run la IP real viene ahi. */
    private String ipDe(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * Reduce el user-agent a "Navegador / Sistema". El valor completo pesa cinco
     * veces mas y no aporta al proposito de la auditoria.
     */
    static String agenteDe(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        String navegador = userAgent.contains("Edg/") ? "Edge"
                : userAgent.contains("OPR/") ? "Opera"
                : userAgent.contains("Chrome/") ? "Chrome"
                : userAgent.contains("Firefox/") ? "Firefox"
                : userAgent.contains("Safari/") ? "Safari"
                : "Otro";
        String sistema = userAgent.contains("Windows") ? "Windows"
                : userAgent.contains("Android") ? "Android"
                : userAgent.contains("iPhone") || userAgent.contains("iPad") ? "iOS"
                : userAgent.contains("Mac OS") ? "macOS"
                : userAgent.contains("Linux") ? "Linux"
                : "Otro";
        return navegador + " / " + sistema;
    }
}
