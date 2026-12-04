package cl.opticas.api.auth;

import cl.opticas.api.comun.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limita los intentos de login fallidos por correo y por IP para frenar la
 * fuerza bruta. Es un contador en memoria: suficiente para una instancia y
 * para el volumen de este producto. Con varias instancias cada una lleva su
 * propia cuenta, lo que solo relaja el limite, no lo rompe.
 *
 * <p>Un login exitoso limpia el contador del correo.
 */
@Component
public class LimitadorIntentosLogin {

    private final int maximoPorCorreo;
    private final int maximoPorIp;
    private final Duration ventana;

    private final Map<String, Registro> porCorreo = new ConcurrentHashMap<>();
    private final Map<String, Registro> porIp = new ConcurrentHashMap<>();

    public LimitadorIntentosLogin(
            @Value("${app.login.max-intentos:5}") int maximoPorCorreo,
            @Value("${app.login.max-intentos-ip:30}") int maximoPorIp,
            @Value("${app.login.ventana-minutos:15}") long ventanaMinutos) {
        this.maximoPorCorreo = maximoPorCorreo;
        this.maximoPorIp = maximoPorIp;
        this.ventana = Duration.ofMinutes(ventanaMinutos);
    }

    /** Registro de intentos de una clave. */
    private static final class Registro {
        private int intentos;
        private Instant expira;

        Registro(int intentos, Instant expira) {
            this.intentos = intentos;
            this.expira = expira;
        }
    }

    /**
     * Comprueba si la clave esta bloqueada. Se llama antes de validar la
     * contrasena para no gastar BCrypt en peticiones ya bloqueadas.
     *
     * <p>El limite por IP es mucho mas alto que el del correo: varias opticas
     * pueden compartir una IP publica (NAT de oficina), y bloquear la IP con
     * el mismo umbral dejaria a todos sin acceso.
     */
    public void exigirNoBloqueado(String correo, String ip) {
        if (bloqueado(porCorreo, normalizar(correo), maximoPorCorreo)
                || bloqueado(porIp, ip, maximoPorIp)) {
            throw ApiException.prohibido(
                    "Demasiados intentos fallidos. Espere unos minutos e intente nuevamente.");
        }
    }

    /** Suma un intento fallido a ambas claves. */
    public void registrarFallo(String correo, String ip) {
        sumar(porCorreo, normalizar(correo));
        sumar(porIp, ip);
    }

    /** Un login correcto libera el contador del correo. */
    public void registrarExito(String correo) {
        porCorreo.remove(normalizar(correo));
    }

    private boolean bloqueado(Map<String, Registro> mapa, String clave, int maximo) {
        if (clave == null || clave.isBlank()) return false;
        Registro registro = mapa.get(clave);
        if (registro == null) return false;
        if (Instant.now().isAfter(registro.expira)) {
            mapa.remove(clave);
            return false;
        }
        return registro.intentos >= maximo;
    }

    private void sumar(Map<String, Registro> mapa, String clave) {
        if (clave == null || clave.isBlank()) return;
        Instant ahora = Instant.now();
        mapa.compute(clave, (k, actual) -> {
            if (actual == null || ahora.isAfter(actual.expira)) {
                return new Registro(1, ahora.plus(ventana));
            }
            actual.intentos++;
            return actual;
        });
        // Limpieza oportunista para que el mapa no crezca sin control.
        if (mapa.size() > 10_000) {
            mapa.entrySet().removeIf(entrada -> ahora.isAfter(entrada.getValue().expira));
        }
    }

    private static String normalizar(String correo) {
        return correo == null ? null : correo.trim().toLowerCase();
    }
}
