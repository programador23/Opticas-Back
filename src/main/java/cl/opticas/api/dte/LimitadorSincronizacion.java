package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Frena la sincronizacion manual con el SII.
 *
 * <p>Cada consulta consume una peticion de la cuota de SimpleAPI (3 por segundo
 * y 40 por minuto). El job programado ya cubre el caso normal cada 5 minutos,
 * asi que el boton solo necesita servir para el caso puntual de "acabo de
 * emitir y quiero saber ya". Sin limite, un usuario apretando el boton agota
 * la cuota y deja sin servicio a todas las opticas.
 *
 * <p>El estado vive en memoria: es un freno de interfaz, no una regla de
 * negocio. Si el proceso se reinicia, el peor caso es una sincronizacion extra.
 */
@Component
public class LimitadorSincronizacion {

    private final Duration esperaMinima;
    private final Map<Long, Instant> ultimaPorOptica = new ConcurrentHashMap<>();

    public LimitadorSincronizacion(
            @Value("${app.dte.sincronizacion-espera-segundos:60}") long esperaSegundos) {
        this.esperaMinima = Duration.ofSeconds(Math.max(esperaSegundos, 0));
    }

    /**
     * Registra un intento de sincronizacion para la optica.
     *
     * @throws ApiException 429 si todavia no paso la espera minima
     */
    public void registrar(Long opticaId) {
        Instant ahora = Instant.now();
        Instant anterior = ultimaPorOptica.get(opticaId);
        if (anterior != null) {
            Duration transcurrido = Duration.between(anterior, ahora);
            if (transcurrido.compareTo(esperaMinima) < 0) {
                long faltan = esperaMinima.minus(transcurrido).toSeconds() + 1;
                throw ApiException.demasiadasSolicitudes(
                        "Espere " + faltan + " segundo" + (faltan == 1 ? "" : "s")
                                + " antes de volver a sincronizar. Cada consulta consume "
                                + "cuota de SimpleAPI.");
            }
        }
        ultimaPorOptica.put(opticaId, ahora);
    }

    /** Segundos que faltan para poder sincronizar de nuevo. Cero si ya se puede. */
    public long segundosRestantes(Long opticaId) {
        Instant anterior = ultimaPorOptica.get(opticaId);
        if (anterior == null) return 0;
        Duration transcurrido = Duration.between(anterior, Instant.now());
        if (transcurrido.compareTo(esperaMinima) >= 0) return 0;
        return esperaMinima.minus(transcurrido).toSeconds() + 1;
    }
}
