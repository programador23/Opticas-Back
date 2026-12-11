package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Cliente HTTP de SimpleAPI-DTE.
 *
 * <p>El flujo real tiene tres pasos, no uno:
 * <ol>
 *   <li>{@code POST /api/v1/dte/generar} - recibe el JSON del documento, el
 *       .pfx y el CAF; devuelve el XML del DTE ya timbrado y firmado.</li>
 *   <li>{@code POST /api/v1/envio/generar} - arma el sobre EnvioBOLETA con el
 *       XML anterior.</li>
 *   <li>{@code POST /api/v1/envio/enviar} - sube el sobre al SII y devuelve el
 *       track id para consultar el estado.</li>
 * </ol>
 *
 * <p>Todas las llamadas son {@code multipart/form-data} con un campo
 * {@code input} (JSON) y archivos adjuntos. La autenticacion es la API key en
 * el encabezado {@code Authorization}, sin el prefijo Bearer.
 */
@Component
public class ClienteSimpleApi {

    private static final Logger registro = LoggerFactory.getLogger(ClienteSimpleApi.class);

    /**
     * El SII demora entre 40 y 80 segundos en entregar un CAF, asi que la
     * espera es mas larga que la de una emision normal.
     */
    private static final Duration ESPERA = Duration.ofSeconds(60);
    private static final Duration ESPERA_FOLIOS = Duration.ofSeconds(180);

    /** Ambiente del SII: 0 = certificacion, 1 = produccion. */
    private static final int AMBIENTE_CERTIFICACION = 0;
    private static final int AMBIENTE_PRODUCCION = 1;

    /** Tipo de envio: 1 = EnvioDTE (facturas), 2 = EnvioBoleta. */
    private static final int TIPO_ENVIO_BOLETA = 2;

    private final ConfiguracionSimpleApi configuracion;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public ClienteSimpleApi(ConfiguracionSimpleApi configuracion) {
        this.configuracion = configuracion;
    }

    /**
     * Paso 1: genera el DTE timbrado y firmado.
     *
     * @param jsonDocumento JSON con Documento + Certificado
     * @param certificadoPfx archivo .pfx de la optica
     * @param cafXml archivo CAF del SII con el rango de folios
     * @return el XML del DTE listo para enviar
     */
    public String generarDte(String jsonDocumento, byte[] certificadoPfx, byte[] cafXml) {
        exigirConfigurado();
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", jsonDocumento)
                .archivo("files", "certificado.pfx", certificadoPfx)
                .archivo("files2", "caf.xml", cafXml);
        Respuesta respuesta = post("/api/v1/dte/generar", cuerpo);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo la generacion del DTE: {} {}",
                    respuesta.estado(), respuesta.cuerpo());
            throw ApiException.conflicto(
                    "El SII rechazo el documento. Revise los datos tributarios y el CAF.");
        }
        String xml = respuesta.cuerpo();
        if (xml == null || !xml.contains("<DTE")) {
            throw ApiException.conflicto("SimpleAPI no devolvio un DTE valido");
        }
        return xml;
    }

    /**
     * Paso 2: arma el sobre EnvioBOLETA que agrupa los DTE.
     *
     * @param jsonCaratula JSON con Certificado + Caratula
     * @param certificadoPfx archivo .pfx
     * @param xmlDte el DTE generado en el paso 1
     * @return el XML del sobre listo para enviar
     */
    public String generarSobre(String jsonCaratula, byte[] certificadoPfx, byte[] xmlDte) {
        exigirConfigurado();
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", jsonCaratula)
                .archivo("files", "certificado.pfx", certificadoPfx)
                .archivo("files2", "dte.xml", xmlDte);
        Respuesta respuesta = post("/api/v1/envio/generar", cuerpo);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo la generacion del sobre: {} {}",
                    respuesta.estado(), respuesta.cuerpo());
            throw ApiException.conflicto("No fue posible armar el sobre de envio al SII");
        }
        String xml = respuesta.cuerpo();
        if (xml == null || !xml.contains("EnvioBOLETA")) {
            throw ApiException.conflicto("SimpleAPI no devolvio un sobre valido");
        }
        return xml;
    }

    /**
     * Paso 3: envia el sobre al SII.
     *
     * @return el track id para consultar el estado despues.
     */
    public String enviarAlSii(byte[] certificadoPfx, String rutEnvia,
                              String clavePfx, byte[] sobreXml) {
        exigirConfigurado();
        String json = "{\"Certificado\":{\"Password\":\"" + escaparJson(clavePfx) + "\","
                + "\"Rut\":\"" + escaparJson(rutEnvia) + "\"},"
                + "\"Ambiente\":" + ambiente() + ","
                + "\"Tipo\":" + TIPO_ENVIO_BOLETA + "}";
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", json)
                .archivo("files", "certificado.pfx", certificadoPfx)
                .archivo("files2", "envio.xml", sobreXml);
        Respuesta respuesta = post("/api/v1/envio/enviar", cuerpo);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo el envio al SII: {} {}",
                    respuesta.estado(), respuesta.cuerpo());
            throw ApiException.conflicto("El SII rechazo el envio del documento");
        }
        String trackId = extraerValor(respuesta.cuerpo(), "trackId");
        if (trackId == null || trackId.isBlank()) {
            throw ApiException.conflicto(
                    "SimpleAPI no devolvio el identificador de seguimiento del envio");
        }
        return trackId;
    }

    /**
     * Consulta el estado del DTE en el SII.
     *
     * <p>Los estados posibles son DOK (recibido y conforme), FAN (no recibido),
     * FAU (no encontrado), RCT (rechazado) y EPR (en proceso).
     */
    public EstadoEnvio consultarEstado(String rutEmisor, String rutReceptor, long folio,
                                       long total, String fechaDte, int tipoDte,
                                       byte[] certificadoPfx, String rutEnvia, String clavePfx) {
        exigirConfigurado();
        String json = "{\"Certificado\":{\"Password\":\"" + escaparJson(clavePfx) + "\","
                + "\"Rut\":\"" + escaparJson(rutEnvia) + "\"},"
                + "\"RutEmpresa\":\"" + escaparJson(rutEmisor) + "\","
                + "\"RutReceptor\":\"" + escaparJson(rutReceptor) + "\","
                + "\"Folio\":" + folio + ","
                + "\"Total\":" + total + ","
                + "\"FechaDTE\":\"" + escaparJson(fechaDte) + "\","
                + "\"Tipo\":" + tipoDte + ","
                + "\"Ambiente\":" + ambiente() + ","
                + "\"ServidorBoletaREST\":true}";
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", json)
                .archivo("files", "certificado.pfx", certificadoPfx);
        Respuesta respuesta = post("/api/v1/consulta/dte", cuerpo);
        if (respuesta.estado() >= 400) {
            return new EstadoEnvio("DESCONOCIDO", respuesta.cuerpo());
        }
        String estado = extraerValor(respuesta.cuerpo(), "estado");
        String glosa = extraerValor(respuesta.cuerpo(), "glosaEstado");
        // Las boletas devuelven codigo/descripcion en vez de estado/glosaEstado.
        if (estado == null) estado = extraerValor(respuesta.cuerpo(), "codigo");
        if (glosa == null) glosa = extraerValor(respuesta.cuerpo(), "descripcion");
        return new EstadoEnvio(estado == null ? "DESCONOCIDO" : estado,
                glosa == null ? respuesta.cuerpo() : glosa);
    }

    /**
     * Genera el PDF de la boleta en formato 80mm.
     *
     * <p>El endpoint espera el <b>DTE</b> timbrado y firmado, no el sobre de
     * envio: al mandarle el sobre responde "There is an error in XML document"
     * porque el elemento raiz no es {@code DTE}.
     *
     * <p>La caratula del {@code input} exige una fecha real. Un string vacio
     * hace que .NET falle al convertir a {@code DateTime} antes de leer el XML.
     *
     * @param dteXml el DTE timbrado y firmado
     * @param fechaResolucion fecha de la resolucion del SII que autoriza el CAF
     */
    public byte[] obtenerPdf(byte[] dteXml, LocalDate fechaResolucion) {
        exigirConfigurado();
        String json = "{\"NumeroResolucion\":0,\"UnidadSII\":\"SII\","
                + "\"FechaResolucion\":\"" + fechaResolucion + "\","
                + "\"Ejecutivo\":\"\",\"Hora\":\"00:00\"}";
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", json)
                .archivo("fileEnvio", "dte.xml", dteXml);
        HttpRequest peticion = peticionMultipart(configuracion.urlVentas(),
                "/api/v1/impresion/pdf/80mm", cuerpo, ESPERA);
        try {
            HttpResponse<byte[]> respuesta = http.send(peticion,
                    HttpResponse.BodyHandlers.ofByteArray());
            if (respuesta.statusCode() >= 400) {
                String detalle = new String(respuesta.body(), StandardCharsets.UTF_8);
                registro.warn("SimpleAPI rechazo la generacion del PDF: {} {}",
                        respuesta.statusCode(), detalle);
                throw ApiException.conflicto(
                        "No fue posible generar el PDF del documento: " + detalle);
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
     * <p>El SII autentica al emisor con su certificado, no con la API key.
     * El endpoint vive en el host de servicios, no en el de ventas, y el tipo
     * de documento va en la ruta. La respuesta es el XML del CAF tal cual, sin
     * envolver en JSON.
     *
     * @param cantidad cuantos folios pedir; debe ser al menos 1
     */
    public CafDescargado descargarCaf(int tipoDte, int cantidad, byte[] certificadoPfx,
                                      String clavePfx, String rutEmisor) {
        exigirConfigurado();
        if (cantidad < 1) {
            throw ApiException.solicitudInvalida("Debe pedir al menos un folio");
        }
        String json = "{\"RutCertificado\":\"" + escaparJson(rutEmisor) + "\","
                + "\"Password\":\"" + escaparJson(clavePfx) + "\","
                + "\"RutEmpresa\":\"" + escaparJson(rutEmisor) + "\","
                + "\"Ambiente\":" + ambiente() + "}";
        Multipart cuerpo = new Multipart(nuevoLimite())
                .campo("input", json)
                .archivo("files", "certificado.pfx", certificadoPfx);
        String ruta = "/api/folios/get/" + tipoDte + "/" + cantidad;
        Respuesta respuesta = post(configuracion.urlServicios(), ruta, cuerpo, ESPERA_FOLIOS);
        if (respuesta.estado() >= 400) {
            registro.warn("SimpleAPI rechazo la descarga de CAF: {} {}",
                    respuesta.estado(), respuesta.cuerpo());
            throw ApiException.conflicto(
                    "No fue posible descargar el CAF. Verifique el certificado y el SII.");
        }
        String xml = respuesta.cuerpo();
        if (xml == null || !xml.contains("<CAF")) {
            throw ApiException.conflicto("SimpleAPI no devolvio un CAF valido");
        }
        Long desde = extraerRango(xml, "D");
        Long hasta = extraerRango(xml, "H");
        if (desde == null || hasta == null) {
            throw ApiException.conflicto("El CAF recibido no trae un rango de folios");
        }
        return new CafDescargado(desde, hasta, xml);
    }

    /** Lee {@code <D>203</D>} o {@code <H>203</H>} del bloque {@code <RNG>} del CAF. */
    private Long extraerRango(String xml, String etiqueta) {
        String apertura = "<" + etiqueta + ">";
        String cierre = "</" + etiqueta + ">";
        int inicio = xml.indexOf(apertura);
        if (inicio < 0) return null;
        inicio += apertura.length();
        int fin = xml.indexOf(cierre, inicio);
        if (fin < 0) return null;
        try {
            return Long.parseLong(xml.substring(inicio, fin).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private int ambiente() {
        return configuracion.produccion() ? AMBIENTE_PRODUCCION : AMBIENTE_CERTIFICACION;
    }

    private void exigirConfigurado() {
        if (!configuracion.configurado()) {
            throw ApiException.solicitudInvalida(
                    "La emision de boletas no esta habilitada en la plataforma");
        }
    }

    private Respuesta post(String ruta, Multipart cuerpo) {
        return post(configuracion.urlVentas(), ruta, cuerpo, ESPERA);
    }

    private Respuesta post(String host, String ruta, Multipart cuerpo, Duration espera) {
        HttpRequest peticion = peticionMultipart(host, ruta, cuerpo, espera);
        try {
                // Se lee como bytes y no como texto: el XML del SII declara
                // ISO-8859-1 y leerlo con UTF-8 corrompe la ñ y las tildes del
                // nombre o el giro, que despues van dentro del timbre firmado.
                HttpResponse<byte[]> respuesta = http.send(peticion,
                        HttpResponse.BodyHandlers.ofByteArray());
                return new Respuesta(respuesta.statusCode(), decodificar(respuesta.body()));
        } catch (java.net.http.HttpTimeoutException ex) {
            registro.warn("SimpleAPI no respondio en {}: {}", espera, ruta);
            throw ApiException.conflicto(
                    "El SII no respondio a tiempo. Reintente en unos minutos.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ApiException.conflicto("La comunicacion con el SII fue interrumpida");
        } catch (Exception ex) {
            registro.warn("Fallo la llamada a SimpleAPI: {}", ex.getMessage());
            throw ApiException.conflicto(
                    "No fue posible comunicarse con el servicio de boletas. Reintente.");
        }
    }

        /**
         * Codifica un XML con el charset que el propio documento declara.
         *
         * <p>El SII entrega los XML en ISO-8859-1 y lo declara en el prologo. Si se
         * guardaran sus bytes como UTF-8, el archivo pasaria a estar en desacuerdo
         * con su propia declaracion: al volver a leerlo el TED saldria con los
         * caracteres no ASCII duplicados y el timbre impreso no verificaria.
         *
         * @see #decodificar(byte[])
         */
            public static byte[] codificar(String xml) {
            if (xml == null) {
                return new byte[0];
            }
            String declarado = charsetDeclarado(xml);
            if (declarado == null) {
                return xml.getBytes(StandardCharsets.UTF_8);
            }
            try {
                return xml.getBytes(java.nio.charset.Charset.forName(declarado));
            } catch (RuntimeException ex) {
                return xml.getBytes(StandardCharsets.ISO_8859_1);
            }
            }

            /**
         * Decodifica el cuerpo respetando el charset que declara.
         *
         * <p>El SII entrega los XML en ISO-8859-1 y lo declara en el prologo. Si se
         * ignorara esa declaracion, cada caracter no ASCII quedaria mal: la ñ del
         * giro se convertiria en dos caracteres y el TED impreso dejaria de calzar
         * con el que el SII firmo. El JSON de las respuestas si viaja en UTF-8.
         */
        static String decodificar(byte[] cuerpo) {
            if (cuerpo == null || cuerpo.length == 0) {
                return "";
            }
            String declarado = charsetDeclarado(new String(cuerpo, StandardCharsets.ISO_8859_1));
            if (declarado == null) {
                return new String(cuerpo, StandardCharsets.UTF_8);
            }
            try {
                return new String(cuerpo, java.nio.charset.Charset.forName(declarado));
            } catch (RuntimeException ex) {
                // Charset desconocido: ISO-8859-1 nunca falla al decodificar.
                return new String(cuerpo, StandardCharsets.ISO_8859_1);
            }
        }

        /** Lee {@code encoding="..."} del prologo XML, o nulo si no es XML. */
        private static String charsetDeclarado(String texto) {
            if (!texto.startsWith("<?xml")) {
                return null;
            }
            int fin = texto.indexOf("?>");
            if (fin < 0) {
                return null;
            }
            String prologo = texto.substring(0, fin);
            int posicion = prologo.indexOf("encoding=");
            if (posicion < 0) {
                return null;
            }
            int comilla = prologo.indexOf('"', posicion);
            if (comilla < 0) {
                comilla = prologo.indexOf('\'', posicion);
            }
            if (comilla < 0) {
                return null;
            }
            int cierre = prologo.indexOf(prologo.charAt(comilla), comilla + 1);
            if (cierre < 0) {
                return null;
            }
            return prologo.substring(comilla + 1, cierre).trim();
        }

    private HttpRequest peticionMultipart(String host, String ruta, Multipart cuerpo,
                                          Duration espera) {
        byte[] contenido = cuerpo.construir();
        return HttpRequest.newBuilder()
                .uri(URI.create(host + ruta))
                .timeout(espera)
                .header("Authorization", configuracion.apiKey())
                .header("Content-Type", "multipart/form-data; boundary=" + cuerpo.limite())
                .POST(HttpRequest.BodyPublishers.ofByteArray(contenido))
                .build();
    }

    /** Boundary unico por peticion: evita colisiones con el contenido. */
    private static String nuevoLimite() {
        return "----Enfoca" + UUID.randomUUID().toString().replace("-", "");
    }

    /** Constructor de multipart/form-data sin dependencias externas. */
    private static final class Multipart {
        private final ByteArrayOutputStream salida = new ByteArrayOutputStream();
        private final String limite;

        Multipart(String limite) {
            this.limite = limite;
        }

        String limite() {
            return limite;
        }

        Multipart campo(String nombre, String valor) {
            return parte(nombre, null, valor.getBytes(StandardCharsets.UTF_8));
        }

        Multipart archivo(String nombre, String nombreArchivo, byte[] contenido) {
            return parte(nombre, nombreArchivo, contenido);
        }

        private Multipart parte(String nombre, String nombreArchivo, byte[] contenido) {
            try {
                salida.write(("--" + limite + "\r\n").getBytes(StandardCharsets.UTF_8));
                if (nombreArchivo == null) {
                    salida.write(("Content-Disposition: form-data; name=\"" + nombre + "\"\r\n\r\n")
                            .getBytes(StandardCharsets.UTF_8));
                } else {
                    salida.write(("Content-Disposition: form-data; name=\"" + nombre
                            + "\"; filename=\"" + nombreArchivo + "\"\r\n"
                            + "Content-Type: application/octet-stream\r\n\r\n")
                            .getBytes(StandardCharsets.UTF_8));
                }
                salida.write(contenido);
                salida.write("\r\n".getBytes(StandardCharsets.UTF_8));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException("No fue posible armar la peticion", ex);
            }
            return this;
        }

        /**
         * Cierra el cuerpo. El boundary se escribe directo en cada parte: no se
         * sustituye despues sobre el payload completo, porque eso corromperia
         * los binarios (certificado, CAF, XML) que contuvieran la cadena.
         */
        byte[] construir() {
            try {
                salida.write(("--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException("No fue posible cerrar la peticion", ex);
            }
            return salida.toByteArray();
        }
    }

    /**
     * Lee un campo de un JSON plano sin importar si viene entre comillas o
     * como numero. {@code trackId} llega como numero, {@code estado} como
     * texto: el mismo lector sirve para ambos.
     */
    private String extraerValor(String json, String campo) {
        if (json == null) return null;
        String patron = "\"" + campo + "\"";
        int posicion = json.indexOf(patron);
        if (posicion < 0) return null;
        int dosPuntos = json.indexOf(':', posicion + patron.length());
        if (dosPuntos < 0) return null;
        int inicio = dosPuntos + 1;
        while (inicio < json.length() && Character.isWhitespace(json.charAt(inicio))) inicio++;
        if (inicio >= json.length()) return null;
        if (json.charAt(inicio) == '"') {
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
        int fin = inicio;
        while (fin < json.length() && ",}] \r\n\t".indexOf(json.charAt(fin)) < 0) fin++;
        String valor = json.substring(inicio, fin).trim();
        return valor.isEmpty() || "null".equals(valor) ? null : valor;
    }

    /** Extrae un campo de texto de un JSON plano sin traer una libreria extra. */
    private String extraerCampo(String json, String campo) {
        return extraerValor(json, campo);
    }

    private String escaparJson(String texto) {
        if (texto == null) return "";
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
