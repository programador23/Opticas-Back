package cl.opticas.api.dte;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuracion de SimpleAPI-DTE.
 *
 * <p>Sin API key el modulo queda deshabilitado: los endpoints responden 503
 * con un mensaje claro y el resto del sistema sigue funcionando. Es el mismo
 * patron que Mercado Pago.
 */
@Component
public class ConfiguracionSimpleApi {

    private final String apiKey;
    private final String urlVentas;
    private final String urlServicios;
    private final String ambiente;

    public ConfiguracionSimpleApi(
            @Value("${app.simpleapi.api-key:}") String apiKey,
            @Value("${app.simpleapi.url-ventas:https://ventas.simpleapi.cl}") String urlVentas,
            @Value("${app.simpleapi.url-servicios:https://servicios.simpleapi.cl}")
            String urlServicios,
            @Value("${app.simpleapi.ambiente:CERTIFICACION}") String ambiente) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.urlVentas = urlVentas == null || urlVentas.isBlank()
                ? "https://ventas.simpleapi.cl" : urlVentas.trim();
        this.urlServicios = urlServicios == null || urlServicios.isBlank()
                ? "https://servicios.simpleapi.cl" : urlServicios.trim();
        this.ambiente = ambiente == null ? "CERTIFICACION" : ambiente.trim().toUpperCase();
    }

    public boolean configurado() {
        return !apiKey.isBlank();
    }

    public String apiKey() {
        return apiKey;
    }

    /** Host de emision: DTE, envio, consulta e impresion. */
    public String urlVentas() {
        return urlVentas;
    }

    /** Host de utilidades: folios (CAF), RCV, BHE y mapas. */
    public String urlServicios() {
        return urlServicios;
    }

    public String ambiente() {
        return ambiente;
    }

    public boolean produccion() {
        return "PRODUCCION".equals(ambiente);
    }
}
