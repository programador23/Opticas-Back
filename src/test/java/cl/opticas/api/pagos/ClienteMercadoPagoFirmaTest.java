package cl.opticas.api.pagos;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClienteMercadoPagoFirmaTest {

    private static final String SECRETO = "ce42413dcec2f4720f0529701e92feca9b39c778054d6a1b2c3d4e5f60718293";

    private ConfiguracionMercadoPago configuracion;
    private ClienteMercadoPago cliente;

    @BeforeEach
    void preparar() {
        configuracion = mock(ConfiguracionMercadoPago.class);
        when(configuracion.webhookSecret()).thenReturn(SECRETO);
        when(configuracion.urlBase()).thenReturn("https://api.mercadopago.com");
        cliente = new ClienteMercadoPago(configuracion, new ObjectMapper());
    }

    private static String firmar(String manifiesto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8)));
    }

    private static String tsActual() {
        return String.valueOf(System.currentTimeMillis());
    }

    @Test
    void aceptaUnaFirmaValidaYReciente() throws Exception {
        String ts = tsActual();
        String manifiesto = "id:123;request-id:req-1;ts:" + ts + ";";
        String firma = "ts=" + ts + ",v1=" + firmar(manifiesto);

        assertTrue(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void rechazaUnaFirmaConHashIncorrecto() {
        String ts = tsActual();
        String firma = "ts=" + ts + ",v1=" + "0".repeat(64);

        assertFalse(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void rechazaUnaFirmaDeOtroDataId() throws Exception {
        String ts = tsActual();
        String manifiesto = "id:999;request-id:req-1;ts:" + ts + ";";
        String firma = "ts=" + ts + ",v1=" + firmar(manifiesto);

        assertFalse(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void rechazaUnTimestampViejoParaEvitarReplay() throws Exception {
        // 48 horas atras: fuera de la ventana de 24 horas.
        String ts = String.valueOf(System.currentTimeMillis() - 48L * 60 * 60 * 1000);
        String manifiesto = "id:123;request-id:req-1;ts:" + ts + ";";
        String firma = "ts=" + ts + ",v1=" + firmar(manifiesto);

        assertFalse(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void rechazaUnTimestampMuyEnElFuturo() throws Exception {
        String ts = String.valueOf(System.currentTimeMillis() + 60L * 60 * 1000);
        String manifiesto = "id:123;request-id:req-1;ts:" + ts + ";";
        String firma = "ts=" + ts + ",v1=" + firmar(manifiesto);

        assertFalse(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void aceptaElTimestampEnSegundos() throws Exception {
        String ts = String.valueOf(System.currentTimeMillis() / 1000);
        String manifiesto = "id:123;request-id:req-1;ts:" + ts + ";";
        String firma = "ts=" + ts + ",v1=" + firmar(manifiesto);

        assertTrue(cliente.firmaValida(firma, "req-1", "123"));
    }

    @Test
    void rechazaSinSecretoConfigurado() {
        when(configuracion.webhookSecret()).thenReturn("");
        String ts = tsActual();

        assertFalse(cliente.firmaValida("ts=" + ts + ",v1=abc", "req-1", "123"));
    }

    @Test
    void rechazaUnaFirmaMalFormada() {
        assertFalse(cliente.firmaValida("basura", "req-1", "123"));
        assertFalse(cliente.firmaValida(null, "req-1", "123"));
        assertFalse(cliente.firmaValida("", "req-1", "123"));
    }

    @Test
    void rechazaUnHashQueNoEsHexadecimal() {
        String ts = tsActual();

        assertFalse(cliente.firmaValida("ts=" + ts + ",v1=zzzz", "req-1", "123"));
    }
}
