package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * El timbre se imprime como PDF417 y de el depende que el papel sea
 * verificable ante el SII, asi que se prueba su geometria y su serializacion.
 */
class ServicioTimbreTest {

    /**
     * TED de ejemplo con la forma real: DD con los campos representativos y
     * FRMT con la firma del CAF. Se deja en una sola linea, como lo entrega
     * SimpleAPI, porque la firma depende de esa serializacion exacta.
     */
    private static final String TED =
            "<TED version=\"1.0\"><DD><RE>76269769-6</RE><TD>39</TD><F>1</F>"
                    + "<FE>2026-12-09</FE><RR>12345678-5</RR><RSR>MARIA GONZALEZ</RSR>"
                    + "<MNT>45000</MNT><IT1>ARMAZON RAY BAN</IT1><CAF version=\"1.0\">"
                    + "<DA><RE>76269769-6</RE><RS>OPTIQUE LIMITADA</RS><TD>39</TD>"
                    + "<RNG><D>1</D><H>500</H></RNG><FA>2026-11-01</FA><RSAPK>"
                    + "<M>123456789</M><E>010001</E></RSAPK><IDK>100</IDK></DA>"
                    + "<FRMA algoritmo=\"SHA1withRSA\">firma-del-caf</FRMA></CAF>"
                    + "<TSTED>2026-12-09T10:15:00</TSTED></DD><FRMT algoritmo=\"SHA1withRSA\">"
                    + "ZmlybWEtZGVsLXRlZA==</FRMT></TED>";

    private static final String XML_DTE =
            "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><DTE version=\"1.0\">"
                    + "<Documento ID=\"F1T39\"><Encabezado><IdDoc><TipoDTE>39</TipoDTE>"
                    + "</IdDoc></Encabezado>" + TED + "</Documento></DTE>";

    private final ServicioTimbre servicio = new ServicioTimbre();

    @Test
    @DisplayName("Genera un SVG con el TED completo")
    void generaSvgDelTedCompleto() {
        ServicioTimbre.Timbre timbre = servicio.generar(XML_DTE.getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.xml()).isEqualTo(TED);
        assertThat(timbre.svg())
                .startsWith("<svg")
                .contains("shape-rendering=\"crispEdges\"")
                .endsWith("</svg>");
    }

    /**
     * El codigo debe entrar en la termica de 80 mm. El modulo no es fijo: se
     * deriva del ancho objetivo, porque el largo del TED cambia entre boletas.
     * Lo que se exige es que nunca baje del minimo legible.
     */
    /**
     * El codigo debe quedar apaisado, como lo imprimen los demas emisores y
     * como lo espera un lector de mano: ancho mayor que alto.
     *
     * <p>No se exige un ratio minimo mas alla de eso. Con el TED mas largo
     * posible el codigo crece en alto y el ratio baja a ~1,27, que sigue siendo
     * apaisado. Forzar un 1,3 obligaria a aplanar el codigo, y aplanarlo achica
     * el modulo hasta volverlo ilegible a 203 dpi: es justo el error que hay
     * que evitar.
     */
    @Test
    @DisplayName("El timbre de una boleta real queda apaisado")
    void quedaApaisadoConTedReal() {
        ServicioTimbre.Timbre timbre = servicio.generar(
                ("<DTE><Documento>" + TimbreMuestra.largo() + "</Documento></DTE>")
                        .getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.anchoMm())
                .as("ancho mayor que alto")
                .isGreaterThan(timbre.altoMm());
    }

    /**
     * La Res. Ex. SII N° 74 de 2020 exige un timbre impreso de al menos
     * 2 por 4,5 cm. El codigo es apaisado, asi que el lado largo (el ancho)
     * debe llegar a 4,5 cm y el corto (el alto) a 2 cm.
     */
    @Test
    @DisplayName("El timbre cumple el minimo de 2 x 4,5 cm que exige el SII")
    void cumpleElTamanoMinimoLegal() {
        for (String ted : new String[]{TimbreMuestra.xml(), TimbreMuestra.largo()}) {
            ServicioTimbre.Timbre timbre = servicio.generar(
                    ("<DTE><Documento>" + ted + "</Documento></DTE>")
                            .getBytes(StandardCharsets.UTF_8));

            assertThat(timbre.anchoMm())
                    .as("lado largo de 4,5 cm (Res. Ex. SII N° 74 de 2020)")
                    .isGreaterThanOrEqualTo(ServicioTimbre.ANCHO_MINIMO_MM);
            assertThat(timbre.altoMm())
                    .as("lado corto de 2 cm (Res. Ex. SII N° 74 de 2020)")
                    .isGreaterThanOrEqualTo(ServicioTimbre.ALTO_MINIMO_MM);
            assertThat(timbre.altoMm())
                    .as("alto maximo de 9 cm (Res. Ex. SII N° 22 de 2016)")
                    .isLessThanOrEqualTo(ServicioTimbre.ALTO_MAXIMO_MM);
        }
    }

    /**
     * El techo real de una boleta son 1.040 caracteres (RSR e IT1 truncados a
     * 40 por el SII, mas tres cadenas RSA de 1024 bits en base64: el modulo del
     * CAF y las dos firmas). Con compactacion BYTE y nivel 5 ese largo no entra
     * en ninguna cantidad de columnas y la emision fallaba.
     */
    @Test
    @DisplayName("Un TED del largo maximo real se codifica en vez de fallar")
    void codificaElTedMasLargoPosible() {
        assertThat(TimbreMuestra.largo().length())
                .as("el fixture debe representar el peor caso real, no uno comodo")
                .isGreaterThanOrEqualTo(1040);

        ServicioTimbre.Timbre timbre = servicio.generar(
                ("<DTE><Documento>" + TimbreMuestra.largo() + "</Documento></DTE>")
                        .getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.modulos()).isPositive();
        assertThat(timbre.svg()).startsWith("<svg").endsWith("</svg>");
    }

    /**
     * Un TED que no entra con nivel de correccion 5 tiene que bajar de nivel en
     * vez de impedir la impresion.
     *
     * <p>El PDF417 tiene un techo de palabras de codigo: con nivel 5 un TED de
     * 1.131 caracteres no entra en ninguna cantidad de columnas y el encoder
     * responde "message too big". Antes de {@code NIVELES_CORRECCION} eso
     * llegaba al usuario como un HTTP 409 y la boleta no se podia imprimir.
     */
    @Test
    @DisplayName("Un TED que no entra con nivel 5 baja de nivel en vez de fallar")
    void bajaElNivelDeCorreccionAntesDeFallar() {
        assertThat(TimbreMuestra.muyLargo().length())
                .as("el fixture debe reproducir el TED que no entra con nivel 5")
                .isGreaterThan(1100);

        ServicioTimbre.Timbre timbre = servicio.generar(
                ("<DTE><Documento>" + TimbreMuestra.muyLargo() + "</Documento></DTE>")
                        .getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.modulos()).isPositive();
        assertThat(timbre.anchoMm()).isGreaterThanOrEqualTo(ServicioTimbre.ANCHO_MINIMO_MM);
        assertThat(timbre.altoMm()).isGreaterThanOrEqualTo(ServicioTimbre.ALTO_MINIMO_MM);
        assertThat(timbre.svg()).startsWith("<svg").endsWith("</svg>");
    }

    /**
     * El modulo tiene que quedar en puntos enteros del cabezal, no en el
     * minimo teorico.
     *
     * <p>Con el TED real de una boleta hay combinaciones que cumplen el minimo
     * legal y quedan apaisadas, pero reparten el ancho en 1,714 puntos por
     * modulo. El cabezal redondea cada barra a 1 o 2 puntos de forma irregular
     * y el timbre sale gris: decodifica en laboratorio, pero el lector de mano
     * no lo resuelve.
     */
    @Test
    @DisplayName("El modulo cae en puntos enteros del cabezal")
    void moduloEnPuntosEnteros() {
        for (String ted : new String[]{TimbreMuestra.xml(), TimbreMuestra.largo()}) {
            ServicioTimbre.Timbre timbre = servicio.generar(
                    ("<DTE><Documento>" + ted + "</Documento></DTE>")
                            .getBytes(StandardCharsets.UTF_8));

            double moduloMm = timbre.anchoMm() / (timbre.modulos() + 4);
            double px203 = moduloMm * 203 / 25.4;

            assertThat(px203)
                    .as("al menos 1 px entero por modulo a 203 dpi")
                    .isGreaterThanOrEqualTo(1.0 - 0.01);
            assertThat(px203)
                    .as("y el modulo es un numero entero de puntos, no una fraccion")
                    .isCloseTo(Math.rint(px203), org.assertj.core.data.Offset.offset(0.01));
        }
    }

    @Test
    @DisplayName("El timbre entra en el ancho de la termica de 80 mm")
    void entraEnElPapel() {
        ServicioTimbre.Timbre timbre = servicio.generar(XML_DTE.getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.anchoMm())
                .isLessThanOrEqualTo(ServicioTimbre.ANCHO_MAXIMO_MM + 0.01);

        double moduloMm = timbre.anchoMm() / (timbre.modulos() + 4);
        assertThat(moduloMm).isGreaterThanOrEqualTo(ServicioTimbre.MODULO_MINIMO_MM);
    }
    /**
     * El SVG debe declarar el tamaño fisico en mm, no en px: si el navegador lo
     * escalara a un tamaño distinto del calculado, cada modulo caeria en una
     * cantidad fraccionaria de puntos del cabezal.
     */
    @Test
    @DisplayName("Declara el tamaño fisico en milimetros")
    void declaraElTamanoEnMilimetros() {
        ServicioTimbre.Timbre timbre = servicio.generar(XML_DTE.getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.svg())
                .containsPattern("width=\"[0-9.]+mm\"")
                .containsPattern("height=\"[0-9.]+mm\"");
    }

    @Test
    @DisplayName("Conserva el TED sin reindentar ni reordenar")
    void noAlteraLaSerializacion() {
        String conRuido = "<DTE><Documento>  <TED version=\"1.0\">\n"
                + "<DD><RE>76269769-6</RE></DD>\n"
                + "<FRMT algoritmo=\"SHA1withRSA\">abc</FRMT>\n"
                + "</TED>  </Documento></DTE>";

        String ted = ServicioTimbre.extraerTed(conRuido);

        assertThat(ted).isEqualTo("<TED version=\"1.0\">\n"
                + "<DD><RE>76269769-6</RE></DD>\n"
                + "<FRMT algoritmo=\"SHA1withRSA\">abc</FRMT>\n"
                + "</TED>");
    }

    @Test
    @DisplayName("Un XML sin TED da un error explicable, no un timbre vacio")
    void rechazaXmlSinTed() {
        assertThatThrownBy(() -> servicio.generar("<DTE/>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no trae el timbre");
    }

    @Test
    @DisplayName("Un TED truncado no se acepta")
    void rechazaTedIncompleto() {
        String truncado = "<DTE><TED version=\"1.0\"><DD><RE>1-9</RE></DD>";
        assertThatThrownBy(() -> servicio.generar(truncado.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiException.class);
    }

    /**
     * El timbre impreso tiene que reproducir byte a byte el TED que firmo el
     * SII. Una conversion de charset de mas (por ejemplo pasar el texto por
     * {@code getBytes(UTF_8)} y releerlo como ISO-8859-1) duplica los bytes de
     * cada caracter no ASCII y rompe la verificacion.
     */
    @Test
    @DisplayName("Conserva los acentos y la ñ al codificar")
    void conservaLosCaracteresNoAscii() {
        String conAcentos = "<TED version=\"1.0\"><DD><RSR>MARÍA PEÑA</RSR>"
                + "<IT1>LENTE OFTÁLMICO</IT1><MNT>1000</MNT></DD>"
                + "<FRMT algoritmo=\"SHA1withRSA\">ZmlybWE=</FRMT></TED>";

        ServicioTimbre.Timbre timbre = servicio.generar(
                ("<DTE><Documento>" + conAcentos + "</Documento></DTE>")
                        .getBytes(StandardCharsets.UTF_8));

        assertThat(timbre.xml())
                .as("el TED se devuelve sin reescribir")
                .isEqualTo(conAcentos)
                .contains("MARÍA PEÑA")
                .contains("LENTE OFTÁLMICO");
        assertThat(timbre.svg()).startsWith("<svg");
    }
}
