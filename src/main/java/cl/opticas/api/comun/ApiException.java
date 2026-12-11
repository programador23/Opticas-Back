package cl.opticas.api.comun;

import org.springframework.http.HttpStatus;

/** Excepcion de negocio con el codigo HTTP asociado. */
public class ApiException extends RuntimeException {

    private final HttpStatus estado;

    public ApiException(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public HttpStatus getEstado() {
        return estado;
    }

    public static ApiException noEncontrado(String mensaje) {
        return new ApiException(HttpStatus.NOT_FOUND, mensaje);
    }

    public static ApiException conflicto(String mensaje) {
        return new ApiException(HttpStatus.CONFLICT, mensaje);
    }

    public static ApiException solicitudInvalida(String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, mensaje);
    }

    public static ApiException prohibido(String mensaje) {
        return new ApiException(HttpStatus.FORBIDDEN, mensaje);
    }

    /** Demasiadas peticiones: se usa para frenar el consumo de cuota externa. */
    public static ApiException demasiadasSolicitudes(String mensaje) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, mensaje);
    }
}
