package cl.opticas.api.auditoria;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recurso sensible al que se accedio. Se arma desde la anotacion {@link Auditado}
 * o, si el endpoint no la declara, se deduce desde la ruta.
 */
public record RecursoAuditado(String nombre, Long id, String accion) {

    /** Solo estos recursos contienen datos personales o clinicos. */
    private static final Set<String> SENSIBLES = Set.of(
            "clientes", "recetas", "libro-recetas", "ordenes", "usuarios", "profesionales");

    private static final Pattern RUTA = Pattern.compile("^/api/([a-z-]+)(?:/(\\d+))?");

    public static RecursoAuditado de(Auditado anotacion, HttpServletRequest request) {
        return new RecursoAuditado(anotacion.recurso(), idDeRuta(request), anotacion.accion());
    }

    /** Devuelve null cuando la ruta no corresponde a un recurso sensible. */
    public static RecursoAuditado deducir(HttpServletRequest request) {
        Matcher coincidencia = RUTA.matcher(request.getRequestURI());
        if (!coincidencia.find()) {
            return null;
        }
        String nombre = coincidencia.group(1);
        if (!SENSIBLES.contains(nombre)) {
            return null;
        }
        return new RecursoAuditado(nombre, idDeRuta(request), accionDe(request.getMethod()));
    }

    private static Long idDeRuta(HttpServletRequest request) {
        Matcher coincidencia = RUTA.matcher(request.getRequestURI());
        if (!coincidencia.find() || coincidencia.group(2) == null) {
            return null;
        }
        return Long.valueOf(coincidencia.group(2));
    }

    private static String accionDe(String metodo) {
        return switch (metodo) {
            case "POST" -> "CREAR";
            case "PUT", "PATCH" -> "MODIFICAR";
            case "DELETE" -> "ELIMINAR";
            default -> "LEER";
        };
    }
}
