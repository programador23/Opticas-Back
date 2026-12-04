package cl.opticas.api.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Registra el acceso a recursos sensibles. Los endpoints que declaran
 * {@link Auditado} se registran con su nombre y accion; el resto se deduce
 * desde la ruta, de modo que no hay que anotar cada controlador.
 */
@Component
public class InterceptorAuditoria implements HandlerInterceptor {

    private final ServicioAuditoria auditoria;

    public InterceptorAuditoria(ServicioAuditoria auditoria) {
        this.auditoria = auditoria;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                @NonNull HttpServletResponse response,
                                @NonNull Object handler, Exception ex) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return;
        }
        Auditado anotacion = metodo.getMethodAnnotation(Auditado.class);
        RecursoAuditado recurso = anotacion != null
                ? RecursoAuditado.de(anotacion, request)
                : RecursoAuditado.deducir(request);
        if (recurso == null) {
            return;
        }
        auditoria.registrar(recurso, response.getStatus(), request);
    }
}
