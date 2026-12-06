package cl.opticas.api.comun;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ManejadorErrores {

    public record ErrorRespuesta(
            LocalDateTime momento,
            int estado,
            String error,
            String mensaje,
            String ruta,
            Map<String, String> detalles
    ) {
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorRespuesta> manejarApi(ApiException ex, HttpServletRequest request) {
        return construir(ex.getEstado(), ex.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorRespuesta> manejarValidacion(MethodArgumentNotValidException ex,
                                                            HttpServletRequest request) {
        Map<String, String> detalles = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            detalles.put(error.getField(), error.getDefaultMessage());
        }
        return construir(HttpStatus.BAD_REQUEST, "Datos invalidos en la solicitud", request, detalles);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorRespuesta> manejarIntegridad(DataIntegrityViolationException ex,
                                                            HttpServletRequest request) {
        return construir(HttpStatus.CONFLICT,
                "La operacion viola una restriccion de integridad de datos", request, null);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorRespuesta> manejarFormato(Exception ex, HttpServletRequest request) {
        return construir(HttpStatus.BAD_REQUEST, "Formato de solicitud invalido", request, null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorRespuesta> manejarAcceso(AccessDeniedException ex, HttpServletRequest request) {
        return construir(HttpStatus.FORBIDDEN, "No tiene permisos para esta operacion", request, null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorRespuesta> manejarAutenticacion(AuthenticationException ex,
                                                               HttpServletRequest request) {
        return construir(HttpStatus.UNAUTHORIZED, "Credenciales invalidas", request, null);
    }

    /**
     * Una ruta inexistente es un 404, no un fallo del servidor. Sin este
     * manejador el {@code @ExceptionHandler(Exception.class)} la captura y la
     * reporta como 500, lo que ensucia los logs y confunde al cliente.
     */
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorRespuesta> manejarNoEncontrado(Exception ex, HttpServletRequest request) {
        return construir(HttpStatus.NOT_FOUND, "El recurso solicitado no existe", request, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorRespuesta> manejarGeneral(Exception ex, HttpServletRequest request) {
        org.slf4j.LoggerFactory.getLogger(ManejadorErrores.class)
                .error("Error no controlado en " + request.getRequestURI(), ex);
        return construir(HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno del servidor", request, null);
    }

    private ResponseEntity<ErrorRespuesta> construir(HttpStatus estado, String mensaje,
                                                     HttpServletRequest request, Map<String, String> detalles) {
        ErrorRespuesta cuerpo = new ErrorRespuesta(
                LocalDateTime.now(),
                estado.value(),
                estado.getReasonPhrase(),
                mensaje,
                request.getRequestURI(),
                detalles
        );
        return ResponseEntity.status(estado).body(cuerpo);
    }
}
