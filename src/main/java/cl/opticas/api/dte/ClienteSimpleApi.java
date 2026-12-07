package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Cliente HTTP de SimpleAPI-DTE.
 *
 * <p>SimpleAPI recibe el DTE ya firmado y lo envia al SII. La firma la hace
 * el backend con el certificado de la optica: la API key solo autentica la
 * llamada, no reemplaza al certificado.
 *
 * <p>Sin API key configurada el modulo responde 503 y el resto del sistema
 * sigue funcionando.
 */
@Component
public class ClienteSimpleApi {

    private static final Logger registro = LoggerFactory.getLogger(ClienteSimpleApi.class);
    private static final Duration ESPERA = Duration.ofSeconds(30);

    private final ConfiguracionSimpleApi configuracion;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public ClienteSimpleApi(ConfiguracionSimpleApi configuracion) {
        this.configuracion = configuracion;
    }

    public boolean habilitado() {
        return configuracion.configurado();
    }

    /**
     * Envia un DTE firmado al SII.
     *
     * @return el track id que el SII asigna para consultar el estado.
     */
    public String enviarDte(String xmlFirmado) {
        exigirConfigurado();
        String cuerpo = "{\"xml\":\"" + escaparJson(xmlFirmado) + "\"}";
        Respuesta respuesta = post("/dte/enviar", cuerpo);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo el envio del DTE: {} {}", respuesta.estado(),
                    respuesta.cuerpo());
            throw ApiException.conflicto(
                    "El SII rechazo el documento. Revise los datos tributarios.");
        }
        String trackId = extraerCampo(respuesta.cuerpo(), "trackId");
        if (trackId == null || trackId.isBlank()) {
            throw ApiException.conflicto(
                    "SimpleAPI no devolvio el identificador de seguimiento del documento");
        }
        return trackId;
    }

    /** Consulta el estado del documento en el SII. */
    public EstadoEnvio consultarEstado(String trackId) {
        exigirConfigurado();
        Respuesta respuesta = get("/dte/estado/" + trackId);
        if (respuesta.estado() >= 400) {
            return new EstadoEnvio("DESCONOCIDO", respuesta.cuerpo());
        }
        String estado = extraerCampo(respuesta.cuerpo(), "estado");
        return new EstadoEnvio(estado == null ? "DESCONOCIDO" : estado, respuesta.cuerpo());
    }

    /**
     * Genera el PDF del documento ya aceptado.
     *
     * <p>Se pide como bytes y no como texto: un PDF es binario y convertirlo a
     * String lo corrompe.
     */
    public byte[] obtenerPdf(String trackId) {
        exigirConfigurado();
        HttpRequest peticion = base("/dte/pdf/" + trackId).GET().build();
        try {
            HttpResponse<byte[]> respuesta = http.send(peticion,
                    HttpResponse.BodyHandlers.ofByteArray());
            if (respuesta.statusCode() >= 400) {
                throw ApiException.conflicto("No fue posible generar el PDF del documento");
            }
            return respuesta.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ApiException.conflicto("La generacion del PDF fue interrumpida");
        } catch (java.io.IOException ex) {
            registro.warn("Fallo la generacion del PDF: {}", ex.getMessage());
            throw ApiException.conflicto("No fue posible generar el PDF del documento");
        }
    }

    /**
     * Descarga el CAF (rango de folios) desde el SII.
     *
     * <p>El SII exige autenticarse con el certificado del emisor para entregar
     * folios: la API key identifica a la plataforma, el certificado identifica
     * a la optica.
     *
     * @return el XML del CAF y el rango autorizado.
     */
    public CafDescargado descargarCaf(Integer tipoDte, byte[] certificadoPfx, String clavePfx) {
        exigirConfigurado();
        String cuerpo = "{\"tipoDte\":" + tipoDte
                + ",\"certificado\":\"" + Base64.getEncoder().encodeToString(certificadoPfx) + "\""
                + ",\"claveCertificado\":\"" + escaparJson(clavePfx) + "\"}";
        Respuesta respuesta = post("/folios/descargar", cuerpo);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo la descarga de CAF: {} {}", respuesta.estado(),
                    respuesta.cuerpo());
            throw ApiException.conflicto(
                    "No fue posible descargar el CAF. Verifique el certificado y el SII.");
        }
        Long desde = extraerNumero(respuesta.cuerpo(), "folioDesde");
        Long hasta = extraerNumero(respuesta.cuerpo(), "folioHasta");
        String xml = extraerCampo(respuesta.cuerpo(), "xml");
        if (desde == null || hasta == null || xml == null) {
            throw ApiException.conflicto("SimpleAPI devolvio un CAF incompleto");
        }
        return new CafDescargado(desde, hasta, xml);
    }

    private void exigirConfigurado() {
        if (!configuracion.configurado()) {
            throw ApiException.solicitudInvalida(
                    "La emision de boletas no esta habilitada en la plataforma");
        }
    }

    private Respuesta post(String ruta, String cuerpo) {
        HttpRequest peticion = base(ruta)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        return ejecutar(peticion);
    }

    private Respuesta get(String ruta) {
        return ejecutar(base(ruta).GET().build());
    }

    private HttpRequest.Builder base(String ruta) {
        return HttpRequest.newBuilder()
                .uri(URI.create(configuracion.urlBase() + ruta))
                .timeout(ESPERA)
                .header("Authorization", "Bearer " + configuracion.apiKey())
                .header("Accept", "application/json");
    }

    private Respuesta ejecutar(HttpRequest peticion) {
        try {
            HttpResponse<String> respuesta = http.send(peticion,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Respuesta(respuesta.statusCode(), respuesta.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ApiException.conflicto("La comunicacion con el SII fue interrumpida");
        } catch (Exception ex) {
            registro.warn("Fallo la llamada a SimpleAPI: {}", ex.getMessage());
            throw ApiException.conflicto(
                    "No fue posible comunicarse con el servicio de boletas. Reintente.");
        }
    }

    /** Extrae un campo de texto de un JSON plano sin traer una libreria extra. */
    private String extraerCampo(String json, String campo) {
        if (json == null) return null;
        String patron = "\"" + campo + "\"";
        int posicion = json.indexOf(patron);
        if (posicion < 0) return null;
        int dosPuntos = json.indexOf(':', posicion + patron.length());
        if (dosPuntos < 0) return null;
        int inicio = json.indexOf('"', dosPuntos + 1);
        if (inicio < 0) return null;
        int fin = inicio + 1;
        while (fin < json.length()) {
            char c = json.charAt(fin);
            if (c == '\\') {
                fin += 2;
                continue;
            }
            if (c == '"') break;
            fin++;
        }
        return json.substring(inicio + 1, Math.min(fin, json.length()));
    }

    private Long extraerNumero(String json, String campo) {
        if (json == null) return null;
        String patron = "\"" + campo + "\"";
        int posicion = json.indexOf(patron);
        if (posicion < 0) return null;
        int dosPuntos = json.indexOf(':', posicion + patron.length());
        if (dosPuntos < 0) return null;
        int inicio = dosPuntos + 1;
        while (inicio < json.length() && !Character.isDigit(json.charAt(inicio))) inicio++;
        int fin = inicio;
        while (fin < json.length() && Character.isDigit(json.charAt(fin))) fin++;
        if (fin == inicio) return null;
        return Long.parseLong(json.substring(inicio, fin));
    }

    private String escaparJson(String texto) {
        return texto.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private record Respuesta(int estado, String cuerpo) {
    }

    public record EstadoEnvio(String estado, String detalle) {
    }

    public record CafDescargado(long folioDesde, long folioHasta, String xml) {
    }
}
