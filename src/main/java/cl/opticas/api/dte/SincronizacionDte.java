package cl.opticas.api.dte;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sincroniza periodicamente los documentos que quedaron en vuelo.
 *
 * <p>Una boleta enviada al SII no queda aceptada en el acto: el SII responde
 * despues. Sin este proceso el documento se queda en ENVIADO para siempre, y
 * una boleta sin veredicto no es un documento tributario valido. Si el SII la
 * rechazo y nadie consulto, la venta queda sin respaldo ante una fiscalizacion.
 *
 * <p>El intervalo es de 5 minutos: el SII suele resolver en segundos, pero
 * consultar mas seguido agotaria la cuota de SimpleAPI (40 consultas por
 * minuto) sin ganar nada.
 */
@Component
public class SincronizacionDte {

    private static final Logger registro = LoggerFactory.getLogger(SincronizacionDte.class);

    private final ServicioDte servicioDte;

    public SincronizacionDte(ServicioDte servicioDte) {
        this.servicioDte = servicioDte;
    }

    /**
     * Consulta el veredicto de los documentos pendientes de todas las opticas.
     *
     * <p>Un fallo no se propaga: si SimpleAPI o el SII no responden, el
     * documento se reintenta en la proxima pasada.
     */
    @Scheduled(fixedDelayString = "${app.dte.sincronizacion-ms:300000}",
            initialDelayString = "${app.dte.sincronizacion-inicial-ms:60000}")
    public void sincronizar() {
        try {
            int consultados = servicioDte.sincronizarPendientes(null);
            if (consultados > 0) {
                registro.info("Sincronizados {} documentos con el SII", consultados);
            }
        } catch (RuntimeException ex) {
            registro.warn("Fallo la sincronizacion de documentos: {}", ex.getMessage());
        }
    }
}
