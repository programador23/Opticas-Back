package cl.opticas.api.dte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El XML del SII declara ISO-8859-1 y hay que respetarlo.
 *
 * <p>El bug que cubre esta prueba: el XML se guardaba con
 * {@code getBytes(UTF_8)} aunque su prologo declarara ISO-8859-1. El archivo
 * quedaba en desacuerdo con su propia declaracion, y al leerlo de vuelta el
 * TED traia la ñ y las tildes duplicadas. El timbre impreso dejaba de calzar
 * con el que el SII firmo, asi que no verificaba.
 */
class CharsetDteTest {

    /** Un XML como el que entrega SimpleAPI, con caracteres no ASCII. */
    private static final String XML = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>"
            + "<DTE><Giro>Venta de articulos opticos y lentes</Giro>"
            + "<RazonSocial>Optica Nunez</RazonSocial>"
            + "<Comuna>Nunoa</Comuna></DTE>";

    @Test
    @DisplayName("Guardar y releer conserva los caracteres no ASCII")
    void idaYVuelta() {
        String conAcentos = XML.replace("Nunez", "Núñez").replace("Nunoa", "Ñuñoa");

        byte[] guardado = ClienteSimpleApi.codificar(conAcentos);
        String releido = ClienteSimpleApi.decodificar(guardado);

        assertThat(releido).isEqualTo(conAcentos);
        // La ñ tiene que ocupar un byte, no dos: es lo que exige ISO-8859-1.
        assertThat(guardado.length).isEqualTo(conAcentos.length());
    }

    @Test
    @DisplayName("Decodifica segun el charset declarado, no asumiendo UTF-8")
    void respetaLaDeclaracion() {
        String conEnie = XML.replace("Nunez", "Núñez");
        // Los bytes van en ISO-8859-1, como los manda el SII.
        byte[] bytes = conEnie.getBytes(StandardCharsets.ISO_8859_1);

        assertThat(ClienteSimpleApi.decodificar(bytes)).contains("Núñez");

        // Leerlos como UTF-8 seria el bug: cada byte alto se vuelve un caracter
        // de reemplazo y el nombre deja de coincidir con el firmado.
        assertThat(new String(bytes, StandardCharsets.UTF_8)).doesNotContain("Núñez");
    }

    @Test
    @DisplayName("Un JSON sin prologo XML se lee como UTF-8")
    void sinPrologo() {
        byte[] json = "{\"estado\":\"DOK\",\"glosa\":\"Recibido\"}"
                .getBytes(StandardCharsets.UTF_8);

        assertThat(ClienteSimpleApi.decodificar(json)).contains("DOK");
    }
}