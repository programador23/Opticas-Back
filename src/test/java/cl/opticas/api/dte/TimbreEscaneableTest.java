package cl.opticas.api.dte;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La prueba que importa: el TED debe decodificarse desde los pixeles a la
 * resolucion del cabezal. 203 dpi es el minimo que exige el SII y el que tiene
 * la termica de prueba; 406 dpi es el doble exacto, que es como se comporta un
 * cabezal de mayor resolucion.
 *
 * <p>No se prueba a 300 dpi a proposito: el modulo mide 1 punto a 203 dpi, y a
 * 300 dpi caeria en 1,478 puntos. Ningun tamaÃ±o fisico de modulo puede ser
 * entero a la vez en 203 y en 300 dpi, asi que el timbre se optimiza para el
 * cabezal que de verdad se usa. Un cabezal de 300 dpi redondea cada barra a 1 o
 * 2 puntos, y eso es inherente a cualquier codigo vectorial, no un defecto de
 * este.
 *
 * <p>Se toma el SVG que se entrega al ticket, se dibuja a esa resolucion como
 * lo haria el rasterizador del driver y se intenta leer. Si esto pasa, el papel
 * impreso se escanea.
 */
class TimbreEscaneableTest {

    /** Cualquier instruccion, en orden de aparicion dentro del path. */
    private static final Pattern INSTRUCCION = Pattern.compile(
            "M(\\d+) (\\d+)\\.5h(\\d+)|m(-?\\d+) 0h(\\d+)");

    private static final Pattern VIEWBOX = Pattern.compile("viewBox=\"0 0 (\\d+) (\\d+)\"");

    /** Ancho declarado en el atributo {@code width}, en mm. */
    private static final Pattern ANCHO_MM = Pattern.compile("width=\"([0-9.]+)mm\"");

    private final ServicioTimbre servicio = new ServicioTimbre();

    /**
     * Dibuja el SVG a la resolucion del cabezal.
     *
     * <p>Se interpretan el viewBox y el path a mano, sin un motor SVG: lo unico
     * que hay son lineas horizontales de una unidad de alto alineadas a la
     * rejilla de modulos, y asi la prueba mide exactamente lo que hara el
     * driver. El path se recorre en orden porque los movimientos relativos
     * dependen del anterior.
     */
    private static BufferedImage rasterizar(String svg, int dpi) {
        Matcher vb = VIEWBOX.matcher(svg);
        assertThat(vb.find()).as("el SVG declara viewBox").isTrue();
        int anchoMod = Integer.parseInt(vb.group(1));
        int altoMod = Integer.parseInt(vb.group(2));

        // El ancho fisico lo declara el propio SVG; de ahi sale la escala real.
        Matcher am = ANCHO_MM.matcher(svg);
        assertThat(am.find()).as("el SVG declara ancho en mm").isTrue();
        double anchoMm = Double.parseDouble(am.group(1));
        double escala = (anchoMm / 25.4 * dpi) / anchoMod;

        int anchoPx = (int) Math.round(anchoMod * escala);
        int altoPx = (int) Math.round(altoMod * escala);

        BufferedImage img = new BufferedImage(anchoPx, altoPx, BufferedImage.TYPE_BYTE_BINARY);
        for (int y = 0; y < altoPx; y++) {
            for (int x = 0; x < anchoPx; x++) {
                img.setRGB(x, y, 0xFFFFFF);
            }
        }

        int cursor = 0;
        int fila = 0;
        Matcher m = INSTRUCCION.matcher(svg);
        while (m.find()) {
            int x;
            int ancho;
            if (m.group(1) != null) {
                x = Integer.parseInt(m.group(1));
                fila = Integer.parseInt(m.group(2));
                ancho = Integer.parseInt(m.group(3));
            } else {
                x = cursor + Integer.parseInt(m.group(4));
                ancho = Integer.parseInt(m.group(5));
            }
            pintar(img, x, fila, ancho, escala, anchoPx, altoPx);
            cursor = x + ancho;
        }
        return img;
    }

    private static void pintar(BufferedImage img, int x, int fila, int ancho,
                               double escala, int anchoPx, int altoPx) {
        int x0 = (int) Math.round(x * escala);
        int x1 = (int) Math.round((x + ancho) * escala);
        int y0 = (int) Math.round(fila * escala);
        int y1 = (int) Math.round((fila + 1) * escala);

        for (int y = y0; y < Math.min(y1, altoPx); y++) {
            for (int px = x0; px < Math.min(x1, anchoPx); px++) {
                img.setRGB(px, y, 0);
            }
        }
    }

    @ParameterizedTest(name = "{0} dpi")
    @ValueSource(ints = {203, 406})
    @DisplayName("El TED dibujado a la resolucion del cabezal se decodifica completo")
    void seDecodificaImpreso(int dpi) throws Exception {
        String xml = "<DTE version=\"1.0\"><Documento ID=\"F12345T39\">"
                + TimbreMuestra.xml() + "</Documento></DTE>";
        ServicioTimbre.Timbre timbre = servicio.generar(xml.getBytes(StandardCharsets.UTF_8));

        Result leido = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(
                        new BufferedImageLuminanceSource(rasterizar(timbre.svg(), dpi)))));

        assertThat(leido.getBarcodeFormat().name()).isEqualTo("PDF_417");
        assertThat(leido.getText()).isEqualTo(timbre.xml());
    }

    /**
     * El caso que importa de verdad: un TED del largo de una boleta real, con
     * la firma RSA de 2048 bits completa. Es el que obliga a reducir el modulo
     * para que el codigo entre en el papel.
     */
    @ParameterizedTest(name = "{0} dpi")
    @ValueSource(ints = {203, 406})
    @DisplayName("Un TED del largo real tambien se decodifica")
    void seDecodificaConTedLargo(int dpi) throws Exception {
        String xml = "<DTE version=\"1.0\"><Documento ID=\"F2T39\">"
                + TimbreMuestra.largo() + "</Documento></DTE>";
        ServicioTimbre.Timbre timbre = servicio.generar(xml.getBytes(StandardCharsets.UTF_8));

        Result leido = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(
                        new BufferedImageLuminanceSource(rasterizar(timbre.svg(), dpi)))));

        assertThat(leido.getBarcodeFormat().name()).isEqualTo("PDF_417");
        assertThat(leido.getText()).isEqualTo(timbre.xml());
    }
}
