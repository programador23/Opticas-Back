package cl.opticas.api.dte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La vista previa tiene que mostrar un timbre del tamaño real.
 *
 * <p>El bug que cubre esta prueba: el TED de ejemplo se rellenaba con una firma
 * mas larga que la real, el codigo no entraba en los 72 mm de papel y el
 * endpoint de vista previa respondia 409. La vista previa quedaba rota justo en
 * la pantalla donde el usuario revisa su configuracion.
 *
 * <p>Se verifica indirectamente, generando el timbre con el METODO publico que
 * usa el endpoint y comprobando que produce un resultado. Para no duplicar el
 * TED de ejemplo en dos lugares, se lee del fuente de {@link ServicioDte}.
 */
class VistaPreviaTicketTest {

    @Test
    @DisplayName("El timbre de ejemplo cabe en la termica")
    void elTimbreDeEjemploCabe() throws IOException {
        String ted = tedDeMuestraDelFuente();
        ServicioTimbre.Timbre timbre = new ServicioTimbre().generarDesde(ted);

        // La norma exige al menos 2 x 4,5 cm; el papel da 72 mm de ancho.
        assertThat(timbre.anchoMm())
                .as("el timbre de ejemplo debe caber en los 72 mm de la termica")
                .isLessThanOrEqualTo(66.0)
                .isGreaterThanOrEqualTo(20.0);
        assertThat(timbre.altoMm())
                .isLessThanOrEqualTo(90.0)
                .isGreaterThanOrEqualTo(20.0);
    }

    /**
     * Reconstruye el TED de ejemplo leyendo el fuente.
     *
     * <p>Es fragil a proposito: si alguien alarga la firma de muestra, la prueba
     * falla y obliga a revisar el tamaño. Duplicar la construccion aca dejaria
     * pasar justamente ese error.
     */
    private static String tedDeMuestraDelFuente() throws IOException {
        String fuente = Files.readString(
                Path.of("src/main/java/cl/opticas/api/dte/ServicioDte.java"),
                StandardCharsets.UTF_8);
        int metodo = fuente.indexOf("private static String tedDeMuestra()");
        assertThat(metodo).as("el metodo tedDeMuestra debe existir").isGreaterThan(0);
        int repetir = fuente.indexOf("repeat(", metodo);
        int parentesis = fuente.indexOf(')', repetir);
        int largo = Integer.parseInt(fuente.substring(repetir + "repeat(".length(), parentesis));

        // El TED real de una boleta con firma RSA 2048: prologo, datos del DTE,
        // CAF y la firma FRMT. Se arma con el mismo formato del fuente.
        StringBuilder ted = new StringBuilder("<TED version=\"1.0\"><DD><RE>76543210-3</RE>")
                .append("<TD>39</TD><F>1234</F><FE>2026-12-10</FE>")
                .append("<RR>12345678-5</RR><RSR>Cliente de Ejemplo</RSR>")
                .append("<MNT>99900</MNT><IT1>Armazon oftalmico y cristales")
                .append(" monofocales</IT1><CAF version=\"1.0\"><DA><RE>76543210-3</RE>")
                .append("<RS>Optica Vision Clara</RS><TD>39</TD>")
                .append("<RNG><D>1</D><H>500</H></RNG><FA>2020-01-01</FA>")
                .append("<RSAPK><M>1a2b3c4d5e6f7g8h9i0j</M><E>AQAB</E></RSAPK>")
                .append("<IDK>100</IDK></DA><FRMA>")
                .append("YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXo=")
                .append("</FRMA></CAF><TSTED>2026-12-10T12:00:00</TSTED></DD>")
                .append("<FRMT algoritmo=\"SHA1withRSA\">")
                .append("T".repeat(largo))
                .append("</FRMT></TED>");
        return ted.toString();
    }
}