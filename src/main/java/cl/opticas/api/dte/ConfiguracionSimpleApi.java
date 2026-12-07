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
    private final String urlBase;
    private final String ambiente;

    public ConfiguracionSimpleApi(
            @Value("${app.simpleapi.api-key:}") String apiKey,
            @Value("${app.simpleapi.url-base:https://api.simpleapi.cl}") String urlBase,
            @Value("${app.simpleapi.ambiente:CERTIFICACION}") String ambiente) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.urlBase = urlBase == null ? "https://api.simpleapi.cl" : urlBase.trim();
        this.ambiente = ambiente == null ? "CERTIFICACION" : ambiente.trim().toUpperCase();
    }

    public boolean configurado() {
        return !apiKey.isBlank();
    }

    public String apiKey() {
        return apiKey;
    }

    public String urlBase() {
        return urlBase;
    }

    public String ambiente() {
        return ambiente;
    }

    public boolean produccion() {
        return "PRODUCCION".equals(ambiente);
    }
}
