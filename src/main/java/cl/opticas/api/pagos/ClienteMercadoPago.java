package cl.opticas.api.pagos;

import cl.opticas.api.comun.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente HTTP de Mercado Pago (Checkout Pro). Solo se usa cuando hay access
 * token configurado; el modo simulado vive en {@link ServicioPagos}.
 */
@Component
public class ClienteMercadoPago {

    private static final Logger registro = LoggerFactory.getLogger(ClienteMercadoPago.class);

    /**
     * Ventana de aceptacion del timestamp del webhook. Mercado Pago reintenta
     * con backoff durante horas, asi que la ventana es amplia: solo descarta
     * notificaciones muy viejas reenviadas a proposito.
     */
    private static final long VENTANA_REPLAY_MS = 24L * 60 * 60 * 1000;

    /** Tolerancia de desfase de reloj hacia el futuro. */
    private static final long DESFASE_RELOJ_MS = 5L * 60 * 1000;

    private final ConfiguracionMercadoPago configuracion;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public ClienteMercadoPago(ConfiguracionMercadoPago configuracion, ObjectMapper objectMapper) {
        this.configuracion = configuracion;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(configuracion.urlBase())
                .build();
    }

    /** Preferencia creada en Mercado Pago. */
    public record Preferencia(String id, String urlCheckout) {
    }

    /** Pago consultado en Mercado Pago. */
    public record PagoExterno(String id, String estado, String referenciaExterna,
                              long montoClp) {
    }

    /**
     * Crea una preferencia de Checkout Pro. El monto va en pesos chilenos,
     * que Mercado Pago trata como moneda sin decimales.
     */
    public Preferencia crearPreferencia(String titulo, long montoClp, String emailPagador,
                                        String referenciaExterna, String urlRetorno,
                                        String urlNotificacion) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("title", titulo);
        item.put("quantity", 1);
        item.put("unit_price", montoClp);
        item.put("currency_id", "CLP");

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("items", List.of(item));
        if (emailPagador != null && !emailPagador.isBlank()) {
            cuerpo.put("payer", Map.of("email", emailPagador));
        }
        cuerpo.put("external_reference", referenciaExterna);

        // Mercado Pago exige HTTPS en back_urls y notification_url. En
        // desarrollo local (http://localhost) se omiten: el pago igual se
        // crea y el retorno se resuelve consultando el estado del pago.
        if (esHttps(urlRetorno)) {
            cuerpo.put("back_urls", Map.of(
                    "success", urlRetorno,
                    "failure", urlRetorno,
                    "pending", urlRetorno));
            cuerpo.put("auto_return", "approved");
        }
        if (esHttps(urlNotificacion)) {
            cuerpo.put("notification_url", urlNotificacion);
        }

        try {
            String respuesta = restClient.post()
                    .uri("/checkout/preferences")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + configuracion.accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(String.class);

            JsonNode nodo = objectMapper.readTree(respuesta);
            String id = nodo.path("id").asText(null);
            String url = urlCheckout(nodo);
            if (id == null || url == null) {
                throw ApiException.solicitudInvalida(
                        "Mercado Pago no devolvio una preferencia valida");
            }
            return new Preferencia(id, url);
        } catch (RestClientException ex) {
            registro.error("No fue posible crear la preferencia de Mercado Pago", ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible iniciar el pago con Mercado Pago. Intente nuevamente.");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            registro.error("Respuesta inesperada de Mercado Pago al crear la preferencia", ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible iniciar el pago con Mercado Pago. Intente nuevamente.");
        }
    }

    /** Mercado Pago solo acepta URLs HTTPS en back_urls y notification_url. */
    private static boolean esHttps(String url) {
        return url != null && url.toLowerCase().startsWith("https://");
    }

    /**
     * Elige la URL del checkout. Con un vendedor de prueba hay que usar
     * sandbox_init_point: el init_point de produccion rechaza a los
     * compradores de prueba con "No puedes pagar con un e-mail corporativo
     * de Mercado Libre". Si sandbox no viene en la respuesta se usa
     * init_point como respaldo.
     */
    String urlCheckout(JsonNode nodo) {
        if (configuracion.usarSandbox()) {
            String sandbox = nodo.path("sandbox_init_point").asText(null);
            if (sandbox != null && !sandbox.isBlank()) {
                return sandbox;
            }
            registro.warn("Mercado Pago no devolvio sandbox_init_point; se usa init_point");
        }
        return nodo.path("init_point").asText(null);
    }

    /** Consulta un pago por su id en Mercado Pago. */
    public PagoExterno consultarPago(String pagoId) {
        try {
            String respuesta = restClient.get()
                    .uri("/v1/payments/{id}", pagoId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + configuracion.accessToken())
                    .retrieve()
                    .body(String.class);

            JsonNode nodo = objectMapper.readTree(respuesta);
            return new PagoExterno(
                    nodo.path("id").asText(pagoId),
                    nodo.path("status").asText(""),
                    nodo.path("external_reference").asText(null),
                    nodo.path("transaction_amount").asLong(0));
        } catch (RestClientException ex) {
            registro.error("No fue posible consultar el pago {} en Mercado Pago", pagoId, ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible verificar el pago con Mercado Pago.");
        } catch (Exception ex) {
            registro.error("Respuesta inesperada de Mercado Pago al consultar el pago {}", pagoId, ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible verificar el pago con Mercado Pago.");
        }
    }

    /**
     * Busca el pago asociado a una referencia externa (el id de nuestro pago).
     * Devuelve null si Mercado Pago todavia no registro ningun pago con esa
     * referencia, que es lo normal mientras el cliente no termina el checkout.
     */
    public PagoExterno consultarPorReferencia(String referenciaExterna) {
        try {
            String respuesta = restClient.get()
                    .uri(uri -> uri.path("/v1/payments/search")
                            .queryParam("external_reference", referenciaExterna)
                            .queryParam("sort", "date_created")
                            .queryParam("criteria", "desc")
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + configuracion.accessToken())
                    .retrieve()
                    .body(String.class);

            JsonNode raiz = objectMapper.readTree(respuesta);
            JsonNode resultados = raiz.path("results");
            if (!resultados.isArray() || resultados.isEmpty()) {
                return null;
            }
            JsonNode primero = resultados.get(0);
            return new PagoExterno(
                    primero.path("id").asText(null),
                    primero.path("status").asText(""),
                    primero.path("external_reference").asText(null),
                    primero.path("transaction_amount").asLong(0));
        } catch (RestClientException ex) {
            registro.error("No fue posible buscar el pago por referencia {}", referenciaExterna, ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible verificar el pago con Mercado Pago.");
        } catch (Exception ex) {
            registro.error("Respuesta inesperada al buscar el pago por referencia {}",
                    referenciaExterna, ex);
            throw ApiException.solicitudInvalida(
                    "No fue posible verificar el pago con Mercado Pago.");
        }
    }

    /**
     * Valida la firma del webhook. Mercado Pago envia
     * `x-signature: ts=<epoch>,v1=<hmac>` y `x-request-id`. El manifiesto es
     * `id:<dataId>;request-id:<requestId>;ts:<ts>;` firmado con HMAC-SHA256.
     * Sin secreto configurado no se puede validar y se rechaza.
     *
     * <p>El timestamp se compara contra la hora actual para descartar
     * notificaciones viejas reenviadas (replay). La ventana es amplia porque
     * Mercado Pago reintenta con backoff durante horas.
     */
    public boolean firmaValida(String firma, String requestId, String dataId) {
        String secreto = configuracion.webhookSecret();
        if (secreto.isEmpty() || firma == null || firma.isBlank()) {
            return false;
        }
        String ts = null;
        String v1 = null;
        for (String parte : firma.split(",")) {
            String[] par = parte.split("=", 2);
            if (par.length != 2) continue;
            if ("ts".equals(par[0].trim())) ts = par[1].trim();
            if ("v1".equals(par[0].trim())) v1 = par[1].trim();
        }
        if (ts == null || v1 == null) {
            return false;
        }
        if (!timestampVigente(ts)) {
            registro.warn("Webhook de Mercado Pago con timestamp fuera de ventana: {}", ts);
            return false;
        }

        List<String> partes = new ArrayList<>();
        if (dataId != null && !dataId.isBlank()) {
            partes.add("id:" + dataId + ";");
        }
        if (requestId != null && !requestId.isBlank()) {
            partes.add("request-id:" + requestId + ";");
        }
        partes.add("ts:" + ts + ";");
        String manifiesto = String.join("", partes);

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] calculado = mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8));
            byte[] recibido = HexFormat.of().parseHex(v1);
            // Comparacion en tiempo constante: evita filtrar la firma por
            // diferencias de tiempo entre el primer byte distinto y el resto.
            return MessageDigest.isEqual(calculado, recibido);
        } catch (Exception ex) {
            registro.error("No fue posible validar la firma del webhook", ex);
            return false;
        }
    }

    /**
     * Acepta timestamps dentro de la ventana de reintentos de Mercado Pago.
     * Se tolera algo de desfase de reloj hacia el futuro.
     */
    private static boolean timestampVigente(String ts) {
        try {
            long marca = Long.parseLong(ts.trim());
            // Mercado Pago envia el ts en milisegundos; se aceptan ambos
            // formatos por si cambia a segundos.
            long marcaMs = marca < 1_000_000_000_000L ? marca * 1000 : marca;
            long ahora = System.currentTimeMillis();
            long diferencia = ahora - marcaMs;
            return diferencia <= VENTANA_REPLAY_MS && diferencia >= -DESFASE_RELOJ_MS;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
