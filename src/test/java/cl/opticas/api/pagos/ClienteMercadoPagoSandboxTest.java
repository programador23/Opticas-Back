package cl.opticas.api.pagos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Seleccion de la URL de checkout. Con un vendedor de prueba hay que usar
 * sandbox_init_point: el init_point de produccion rechaza a los compradores
 * de prueba con "No puedes pagar con un e-mail corporativo de Mercado Libre".
 */
class ClienteMercadoPagoSandboxTest {

    private static final String PROD = "https://www.mercadopago.cl/checkout/v1/redirect?pref_id=abc";
    private static final String SANDBOX = "https://sandbox.mercadopago.cl/checkout/v1/redirect?pref_id=abc";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ClienteMercadoPago cliente(boolean usarSandbox) {
        ConfiguracionMercadoPago configuracion = mock(ConfiguracionMercadoPago.class);
        when(configuracion.usarSandbox()).thenReturn(usarSandbox);
        when(configuracion.urlBase()).thenReturn("https://api.mercadopago.com");
        return new ClienteMercadoPago(configuracion, objectMapper);
    }

    private JsonNode preferencia(String initPoint, String sandboxInitPoint) {
        var nodo = objectMapper.createObjectNode();
        nodo.put("id", "abc");
        if (initPoint != null) {
            nodo.put("init_point", initPoint);
        }
        if (sandboxInitPoint != null) {
            nodo.put("sandbox_init_point", sandboxInitPoint);
        }
        return nodo;
    }

    @Test
    void sinSandboxUsaInitPoint() {
        assertEquals(PROD, cliente(false).urlCheckout(preferencia(PROD, SANDBOX)));
    }

    @Test
    void conSandboxUsaSandboxInitPoint() {
        assertEquals(SANDBOX, cliente(true).urlCheckout(preferencia(PROD, SANDBOX)));
    }

    @Test
    void conSandboxSinSandboxInitPointCaeAInitPoint() {
        assertEquals(PROD, cliente(true).urlCheckout(preferencia(PROD, null)));
    }

    @Test
    void conSandboxYCampoVacioCaeAInitPoint() {
        assertEquals(PROD, cliente(true).urlCheckout(preferencia(PROD, "  ")));
    }

    @Test
    void sinInitPointDevuelveNull() {
        assertNull(cliente(false).urlCheckout(preferencia(null, SANDBOX)));
    }
}
