package cl.opticas.api.ordenes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Barre las cotizaciones vencidas.
 *
 * <p>Una cotizacion es una oferta de precio, no una venta. Si el cliente no
 * vuelve en el plazo configurado, los precios ya no sirven y la orden solo
 * ensucia el tablero de taller.
 *
 * <p>Corre cada hora y no al arrancar: si la aplicacion se reinicia en medio
 * de una operacion, no queremos que borre cotizaciones mientras el usuario
 * las esta mirando.
 */
@Component
public class LimpiadorCotizaciones {

    private static final Logger registro = LoggerFactory.getLogger(LimpiadorCotizaciones.class);

    private final ServicioOrdenes servicioOrdenes;
    private final int horasVigencia;

    public LimpiadorCotizaciones(ServicioOrdenes servicioOrdenes,
                                 @Value("${app.cotizacion.horas-vigencia:24}") int horasVigencia) {
        this.servicioOrdenes = servicioOrdenes;
        this.horasVigencia = horasVigencia;
    }

    @Scheduled(fixedDelayString = "${app.cotizacion.barrido-ms:3600000}",
            initialDelayString = "${app.cotizacion.barrido-inicial-ms:60000}")
    public void limpiar() {
        try {
            int eliminadas = servicioOrdenes.eliminarCotizacionesVencidas(horasVigencia);
            if (eliminadas > 0) {
                registro.info("Se eliminaron {} cotizaciones vencidas ({} h de vigencia)",
                        eliminadas, horasVigencia);
            }
        } catch (Exception ex) {
            // Un fallo del barrido no debe tumbar la aplicacion: se reintenta
            // en el siguiente ciclo.
            registro.error("No fue posible limpiar las cotizaciones vencidas", ex);
        }
    }
}
