package cl.opticas.api.dte;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fija los contratos de respuesta de SimpleAPI que no son obvios.
 *
 * <p>Dos trampas que costaron un bug real:
 * <ul>
 *   <li>{@code trackId} llega como numero, no como texto.</li>
 *   <li>La consulta de boleta devuelve {@code codigo}/{@code descripcion} en
 *       vez de {@code estado}/{@code glosaEstado}.</li>
 * </ul>
 */
class ClienteSimpleApiRespuestasTest {

    private HttpServer servidor;
    private final AtomicReference<String> respuesta = new AtomicReference<>();

    @BeforeEach
    void levantar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            intercambio.getRequestBody().readAllBytes();
            byte[] salida = respuesta.get().getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, salida.length);
            try (OutputStream os = intercambio.getResponseBody()) {
                os.write(salida);
            }
        });
        servidor.start();
    }

    @AfterEach
    void bajar() {
        servidor.stop(0);
    }

    private ClienteSimpleApi cliente() {
        String base = "http://127.0.0.1:" + servidor.getAddress().getPort();
        return new ClienteSimpleApi(new ConfiguracionSimpleApi(
                "api-key-de-prueba", base, base, "CERTIFICACION"));
    }

    @Test
    @DisplayName("Lee el trackId cuando viene como numero")
    void leeTrackIdNumerico() {
        respuesta.set("""
                {"rutEnvia":"17096073-4","estado":"REC","ok":true,
                 "glosa":"","trackId":21340555}
                """);

        String trackId = cliente().enviarAlSii(new byte[]{1}, "17096073-4", "clave",
                "<EnvioBOLETA/>".getBytes(StandardCharsets.UTF_8));

        assertThat(trackId).isEqualTo("21340555");
    }

    @Test
    @DisplayName("La consulta de boleta usa codigo y descripcion")
    void leeEstadoDeBoleta() {
        respuesta.set("""
                {"responseXml":null,"estado":null,"ok":false,"glosaEstado":null,
                 "codigo":"FAU","descripcion":"Documento No Recibido por el SII"}
                """);

        ClienteSimpleApi.EstadoEnvio estado = cliente().consultarEstado(
                "76269769-6", "66666666-6", 1, 990, "2026-12-07", 39,
                new byte[]{1}, "17096073-4", "clave");

        assertThat(estado.estado()).isEqualTo("FAU");
        assertThat(estado.detalle()).isEqualTo("Documento No Recibido por el SII");
    }

    @Test
    @DisplayName("La consulta de factura usa estado y glosaEstado")
    void leeEstadoDeFactura() {
        respuesta.set("""
                {"estado":"DOK","ok":true,"glosaEstado":"DTE Recibido"}
                """);

        ClienteSimpleApi.EstadoEnvio estado = cliente().consultarEstado(
                "76269769-6", "66666666-6", 1, 990, "2026-12-07", 33,
                new byte[]{1}, "17096073-4", "clave");

        assertThat(estado.estado()).isEqualTo("DOK");
        assertThat(estado.detalle()).isEqualTo("DTE Recibido");
    }
}
