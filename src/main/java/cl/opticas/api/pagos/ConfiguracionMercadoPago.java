package cl.opticas.api.pagos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuracion de Mercado Pago. Si no hay access token la plataforma opera
 * en modo simulado: el checkout se resuelve localmente para poder probar el
 * flujo completo sin credenciales.
 */
@Component
public class ConfiguracionMercadoPago {

    private final String accessToken;
    private final String webhookSecret;
    private final String urlBase;
    private final String urlFrontend;
    private final String urlBackend;

    public ConfiguracionMercadoPago(
            @Value("${app.mercadopago.access-token:}") String accessToken,
            @Value("${app.mercadopago.webhook-secret:}") String webhookSecret,
            @Value("${app.mercadopago.url-base:https://api.mercadopago.com}") String urlBase,
            @Value("${app.mercadopago.url-frontend:http://localhost:5173}") String urlFrontend,
            @Value("${app.mercadopago.url-backend:}") String urlBackend) {
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
        this.urlBase = urlBase;
        this.urlFrontend = urlFrontend;
        this.urlBackend = urlBackend == null ? "" : urlBackend.trim();
    }

    /** Sin token no se puede hablar con Mercado Pago: se usa el modo simulado. */
    public boolean configurado() {
        return !accessToken.isEmpty();
    }

    public String accessToken() {
        return accessToken;
    }

    public String webhookSecret() {
        return webhookSecret;
    }

    public String urlBase() {
        return urlBase;
    }

    public String urlFrontend() {
        return urlFrontend;
    }

    /**
     * URL publica del backend, usada para el webhook. Es independiente del
     * frontend: en desarrollo se apunta a un tunel (ngrok/cloudflared) y en
     * produccion a la URL de Cloud Run. Vacia significa que no se envia
     * notification_url y el pago se confirma solo al consultar su estado.
     */
    public String urlBackend() {
        return urlBackend;
    }
}
