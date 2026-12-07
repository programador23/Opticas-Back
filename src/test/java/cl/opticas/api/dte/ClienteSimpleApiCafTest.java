package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica la descarga de CAF contra un servidor local que imita a SimpleAPI.
 *
 * <p>El CAF real llega como XML crudo con el rango en {@code <RNG><D>/<H>}, no
 * como JSON con {@code folioDesde}/{@code folioHasta}. Este test fija ese
 * contrato para que un cambio de formato no pase inadvertido.
 */
class ClienteSimpleApiCafTest {

    private static final String CAF = """
            <?xml version="1.0"?>
            <AUTORIZACION>
                <CAF version="1.0">
                    <DA>
                        <RE>76269769-6</RE>
                        <TD>39</TD>
                        <RNG>
                            <D>203</D>
                            <H>302</H>
                        </RNG>
                    </DA>
                </CAF>
            </AUTORIZACION>
            """;

    private HttpServer servidor;
    private final AtomicReference<String> rutaRecibida = new AtomicReference<>();
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();

    @BeforeEach
    void levantar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            rutaRecibida.set(intercambio.getRequestURI().getPath());
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8));
            byte[] salida = CAF.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/xml");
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
    @DisplayName("Pide el CAF al host de servicios con el tipo y la cantidad en la ruta")
    void usaLaRutaReal() {
        cliente().descargarCaf(39, 100, new byte[]{1, 2, 3}, "clave", "76269769-6");

        assertThat(rutaRecibida.get()).isEqualTo("/api/folios/get/39/100");
        assertThat(autorizacion.get()).isEqualTo("api-key-de-prueba");
    }

    @Test
    @DisplayName("El JSON de entrada usa RutCertificado, RutEmpresa y Ambiente")
    void armaElJsonDeEntrada() {
        cliente().descargarCaf(39, 100, new byte[]{1, 2, 3}, "clave", "76269769-6");

        assertThat(cuerpo.get())
                .contains("\"RutCertificado\":\"76269769-6\"")
                .contains("\"RutEmpresa\":\"76269769-6\"")
                .contains("\"Password\":\"clave\"")
                .contains("\"Ambiente\":0");
    }

    @Test
    @DisplayName("Lee el rango de folios del XML del CAF")
    void leeElRangoDelXml() {
        ClienteSimpleApi.CafDescargado caf = cliente()
                .descargarCaf(39, 100, new byte[]{1, 2, 3}, "clave", "76269769-6");

        assertThat(caf.folioDesde()).isEqualTo(203);
        assertThat(caf.folioHasta()).isEqualTo(302);
        assertThat(caf.xml()).contains("<AUTORIZACION>");
    }

    @Test
    @DisplayName("Rechaza una cantidad de folios menor a uno")
    void exigeCantidadPositiva() {
        assertThatThrownBy(() -> cliente()
                .descargarCaf(39, 0, new byte[]{1, 2, 3}, "clave", "76269769-6"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("al menos un folio");
    }
}
