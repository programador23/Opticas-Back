package cl.opticas.api.dte;

import cl.opticas.api.comun.MedioPago;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.Pago;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El ticket se imprime desde una imagen monocroma, no desde HTML ni desde un
 * PDF.
 *
 * <p>Lo que hay que probar no es que la imagen exista, sino dos cosas que son
 * las que rompian el timbre en el papel: que no haya ni un pixel gris (un
 * cabezal de 1 bit imprime el gris como entramado sucio) y que el PDF417 se
 * pueda leer desde los pixeles.
 */
class TicketImagenTest {

    private final ServicioTimbre servicioTimbre = new ServicioTimbre();

    @Test
    @DisplayName("El ticket es monocromo: no tiene ni un pixel intermedio")
    void sinPixelesGrises() throws Exception {
        byte[] png = ticket(TimbreMuestra.largo());
        BufferedImage imagen = leer(png);

        int grises = 0;
        for (int y = 0; y < imagen.getHeight(); y++) {
            for (int x = 0; x < imagen.getWidth(); x++) {
                int rgb = imagen.getRGB(x, y) & 0xFFFFFF;
                if (rgb != 0x000000 && rgb != 0xFFFFFF) {
                    grises++;
                }
            }
        }

        assertThat(imagen.getType())
                .as("paleta indexada: el modelo de color no admite tonos intermedios")
                .isEqualTo(BufferedImage.TYPE_BYTE_BINARY);
        assertThat(grises)
                .as("un cabezal de 1 bit imprime el gris como entramado sucio")
                .isZero();
    }

    @Test
    @DisplayName("El timbre impreso en la imagen se decodifica completo")
    void elTimbreDecodifica() throws Exception {
        String ted = TimbreMuestra.xml();
        BufferedImage imagen = leer(ticket(ted));

        // ZXing busca el codigo en toda la hoja, asi que no hace falta recortar.
        Result leido = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(
                        new BufferedImageLuminanceSource(imagen))));

        assertThat(leido.getBarcodeFormat().name()).isEqualTo("PDF_417");
        assertThat(leido.getText()).isEqualTo(ted);
    }

    @Test
    @DisplayName("La hoja mide exactamente lo que el cabezal puede imprimir")
    void dimensionesDelCabezal() throws Exception {
        BufferedImage imagen = leer(ticket(TimbreMuestra.xml()));

        assertThat(imagen.getWidth()).isEqualTo(ServicioTicketImagen.ANCHO);
        assertThat(imagen.getHeight()).isEqualTo(ServicioTicketImagen.ALTO);
    }

    // --- Apoyo -------------------------------------------------------

    private byte[] ticket(String ted) throws Exception {
        ServicioTimbre.Codigo codigo = servicioTimbre.codigo(
                ("<DTE><Documento>" + ted + "</Documento></DTE>")
                        .getBytes(StandardCharsets.UTF_8));

        Optica optica = new Optica();
        optica.setNombre("Optica Vision Clara");
        optica.setRutEmpresa("76543210-3");
        optica.setDireccion("Av. Providencia 1234");
        optica.setComuna("Providencia");

        Orden orden = new Orden();
        orden.setNumeroOrden(42L);
        orden.setSubtotalClp(40000);
        orden.setDescuentoClp(0);
        orden.setTotalClp(40000);

        OrdenItem item = new OrdenItem();
        item.setDescripcion("ARMAZON RAY BAN RB2140");
        item.setCantidad(1);
        item.setPrecioUnitarioClp(40000);
        orden.agregarItem(item);

        Pago pago = new Pago();
        pago.setMontoClp(40000);
        pago.setMedioPago(MedioPago.EFECTIVO);

        DocumentoTributario documento = new DocumentoTributario();
        documento.setFolio(7L);
        documento.setNetoClp(33613);
        documento.setIvaClp(6387);
        documento.setTotalClp(40000);

        byte[] png = new ServicioTicketImagen().generar(
                optica, orden, null, List.of(pago), documento, codigo);

        Path destino = Path.of("target", "ticket-imagen.png");
        Files.createDirectories(destino.getParent());
        Files.write(destino, png);
        return png;
    }

    private static BufferedImage leer(byte[] png) throws Exception {
        try (ByteArrayInputStream entrada = new ByteArrayInputStream(png)) {
            BufferedImage imagen = ImageIO.read(entrada);
            assertThat(imagen).isNotNull();
            return imagen;
        }
    }
}
