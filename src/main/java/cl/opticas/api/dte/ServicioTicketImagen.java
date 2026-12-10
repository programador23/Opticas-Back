package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.Pago;
import com.google.zxing.common.BitMatrix;
import org.springframework.stereotype.Component;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;

/**
 * Dibuja el ticket de una venta como PNG monocromo a la resolucion del cabezal.
 *
 * <h2>Por que una imagen de 1 bit</h2>
 *
 * <p>El ticket se imprimia como HTML y se mandaba a imprimir con
 * {@code window.print()}. Ese camino no se puede controlar: el navegador ubica
 * cada elemento en una coordenada fraccionaria de punto del cabezal y
 * antialiasa los bordes. En el PDF417, que es una rejilla de modulos de un
 * punto, eso alcanza para destruir el codigo: medido en Chromium a 203 dpi, el
 * timbre salia con 41,8% de pixeles grises.
 *
 * <p>Armar el ticket como PDF tampoco sirve, aunque el dibujo sea vectorial:
 * el visor de PDF de Chrome ignora {@code window.print()} tanto en un iframe
 * como en una ventana abierta con {@code window.open}. Verificado en Chromium:
 * {@code contentWindow.print()} responde sin error y {@code beforeprint} nunca
 * se dispara.
 *
 * <p>Queda el camino que si funciona: el servidor dibuja la hoja completa en
 * una imagen de <b>exactamente</b> los puntos que tiene el cabezal (575 x
 * 1677 a 203 dpi) con paleta de 1 bit, sin antialias. El navegador solo tiene
 * que escalarla a 1:1 y {@code window.print()} funciona, porque es una imagen
 * en el documento normal y no un visor externo.
 *
 * <h2>Geometria</h2>
 *
 * <p>Todo se dibuja en puntos del cabezal, que es la rejilla real de la
 * impresora. Un caracter mide un numero entero de puntos y cada racha del
 * timbre cae en un punto entero, asi que no hay bordes intermedios que
 * redondear: la imagen no tiene ni un tono intermedio.
 */
@Component
public class ServicioTicketImagen {

    /** Resolucion del cabezal de la termica de 80 mm. */
    private static final int DPI = ServicioTimbre.DPI_CABEZAL;

    /** Ancho del area imprimible del driver: 72 mm a 203 dpi. */
    static final int ANCHO = (int) Math.floor(72.0 * DPI / 25.4);

    /** Alto de la hoja: 210 mm, el menor papel que declara el driver POS-80. */
    static final int ALTO = (int) Math.round(210.0 * DPI / 25.4);

    /**
     * Margen izquierdo en puntos.
     *
     * <p>El cabezal no imprime los ~2 primeros milimetros del borde, asi que el
     * contenido arranca corrido y no pegado a la izquierda.
     */
    private static final int MARGEN_IZQ = 16;

    /** Margen derecho: cubre los ~2 mm que el cabezal recorta por ese lado. */
    private static final int MARGEN_DER = 16;

    private static final int ANCHO_UTIL = ANCHO - MARGEN_IZQ - MARGEN_DER;

    /** Cuerpo del texto, en puntos. 26 puntos = 3,25 mm. */
    private static final int TEXTO = 26;

    private static final int TEXTO_CHICO = 22;

    private static final int TITULO = 32;

    private static final int ROTULO = 30;

    /** Avance vertical entre lineas, en puntos. */
    private static final int INTERLINEA = 32;

    private static final int INTERLINEA_CHICA = 27;

    private static final int INTERLINEA_TITULO = 38;

    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private static final NumberFormat CLP =
            NumberFormat.getIntegerInstance(new Locale("es", "CL"));

    /** Nombre logico de la tipografia: se resuelve a una monoespaciada del sistema. */
    private static final String TIPOGRAFIA = Font.MONOSPACED;

    /**
     * Dibuja el ticket.
     *
     * @param optica    emisor, para el encabezado
     * @param orden     venta, con items ya cargados
     * @param cliente   receptor, o {@code null} si la boleta es anonima
     * @param pagos     abonos registrados, para el detalle de pago
     * @param documento boleta emitida, o {@code null} para el comprobante no fiscal
     * @param timbre    codigo del TED, o {@code null} si no lleva timbre
     */
    public byte[] generar(Optica optica, Orden orden, Cliente cliente, List<Pago> pagos,
                          DocumentoTributario documento, ServicioTimbre.Codigo timbre) {
        BufferedImage imagen = new BufferedImage(ANCHO, ALTO, BufferedImage.TYPE_BYTE_BINARY);
        Pintor pintor = new Pintor(imagen);

        encabezado(pintor, optica);
        pintor.separador();
        rotulo(pintor, documento);
        pintor.separador();
        receptor(pintor, orden, cliente);
        pintor.separador();
        items(pintor, orden.getItems());
        pintor.separador();
        totales(pintor, orden, documento);
        pagos(pintor, pagos);
        if (timbre != null) {
            timbre(pintor, timbre);
        }
        pintor.separador();
        pintor.texto("Gracias por su compra", TEXTO_CHICO, true, false);
        if (optica.getPieDocumento() != null && !optica.getPieDocumento().isBlank()) {
            pintor.parrafo(optica.getPieDocumento(), TEXTO_CHICO, true, false);
        }

        return png(imagen);
    }


    private static byte[] png(BufferedImage imagen) {
        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            ImageIO.write(imagen, "png", salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No fue posible generar la imagen del ticket", ex);
        }
    }

    // --- Secciones ---------------------------------------------------

    private void encabezado(Pintor pintor, Optica optica) {
        pintor.centrado(optica.getNombre(), TITULO, true);
        String razon = optica.getRazonSocial() != null && !optica.getRazonSocial().isBlank()
                ? optica.getRazonSocial()
                : optica.getNombre();
        pintor.parrafo(razon, TEXTO_CHICO, true, false);
        pintor.centrado("RUT " + optica.getRutEmpresa(), TEXTO_CHICO, false);
        if (optica.getGiro() != null && !optica.getGiro().isBlank()) {
            pintor.parrafo(optica.getGiro(), TEXTO_CHICO, true, false);
        }
        pintor.parrafo(optica.getDireccion(), TEXTO_CHICO, true, false);
        pintor.parrafo(optica.getComuna(), TEXTO_CHICO, true, false);
        if (optica.getTelefono() != null && !optica.getTelefono().isBlank()) {
            pintor.parrafo("Fono " + optica.getTelefono(), TEXTO_CHICO, true, false);
        }
    }

    private void rotulo(Pintor pintor, DocumentoTributario documento) {
        if (documento != null) {
            pintor.centrado("BOLETA ELECTRONICA", ROTULO, true);
            pintor.centrado("FOLIO " + documento.getFolio(), ROTULO, true);
        } else {
            pintor.centrado("COMPROBANTE", ROTULO, true);
            pintor.centrado("NO FISCAL", ROTULO, true);
        }
    }

    private void receptor(Pintor pintor, Orden orden, Cliente cliente) {
        pintor.texto("Fecha: " + orden.getCreadoEn().format(FECHA_HORA), TEXTO, false, false);
        pintor.texto("Orden N\u00b0 " + orden.getNumeroOrden(), TEXTO, false, false);
        String nombre = cliente != null ? cliente.getNombreCompleto() : null;
        String rut = cliente != null ? cliente.getRut() : null;
        pintor.parrafo("Cliente: " + (nombre == null || nombre.isBlank() ? "-" : nombre),
                TEXTO, false, false);
        if (rut != null && !rut.isBlank()) {
            pintor.texto("RUT: " + rut, TEXTO, false, false);
        }
    }

    private void items(Pintor pintor, List<OrdenItem> items) {
        for (OrdenItem item : items) {
            String importe = clp(item.subtotal());
            int ancho = pintor.caracteresDisponibles(TEXTO) - importe.length() - 1;
            List<String> lineas = envolver(
                    item.getCantidad() + " " + item.getDescripcion(), Math.max(8, ancho));
            pintor.fila(lineas.get(0), importe, TEXTO, false);
            for (String resto : lineas.subList(1, lineas.size())) {
                pintor.texto(resto, TEXTO_CHICO, false, false);
            }
        }
    }

    /**
     * Totales del ticket.
     *
     * <p>Con boleta manda el documento: sus montos se congelaron al emitir y
     * son los que el SII tiene registrados. Mostrar el total actual de la orden
     * junto a un desglose de IVA del DTE daria dos cifras distintas en la misma
     * boleta. Sin boleta se usan los montos de la orden.
     */
    private void totales(Pintor pintor, Orden orden, DocumentoTributario documento) {
        if (documento != null) {
            pintor.fila("Neto", clp(documento.getNetoClp()), TEXTO, false);
            pintor.fila("IVA 19%", clp(documento.getIvaClp()), TEXTO, false);
            pintor.fila("TOTAL", clp(documento.getTotalClp()), TEXTO + 4, true);
            return;
        }
        pintor.fila("Subtotal", clp(orden.getSubtotalClp()), TEXTO, false);
        if (orden.getDescuentoClp() > 0) {
            pintor.fila("Descuento", "-" + clp(orden.getDescuentoClp()), TEXTO, false);
        }
        pintor.fila("TOTAL", clp(orden.getTotalClp()), TEXTO + 4, true);
    }

    private void pagos(Pintor pintor, List<Pago> pagos) {
        if (pagos == null || pagos.isEmpty()) {
            return;
        }
        pintor.separador();
        for (Pago pago : pagos) {
            if (pago.isAnulado()) {
                continue;
            }
            pintor.fila(medioPago(pago), clp(pago.getMontoClp()), TEXTO, false);
        }
    }

    private static String medioPago(Pago pago) {
        return switch (pago.getMedioPago()) {
            case EFECTIVO -> "Efectivo";
            case TARJETA -> "Tarjeta";
            case TRANSFERENCIA -> "Transferencia";
        };
    }

    /**
     * Dibuja el PDF417 centrado en la hoja.
     *
     * <p>Cada racha se pinta como un rectangulo de ancho y alto enteros, en la
     * misma rejilla de puntos del cabezal. El centrado tambien se redondea a
     * punto entero: un desplazamiento fraccionario obligaria a repartir el
     * modulo entre dos puntos y el codigo saldria gris.
     */
    private void timbre(Pintor pintor, ServicioTimbre.Codigo codigo) {
        pintor.separador();
        BitMatrix matriz = codigo.matriz();
        int modulo = codigo.puntosPorModulo();
        int ancho = codigo.anchoDots();
        int alto = codigo.altoDots();
        int x = Math.round((ANCHO - ancho) / 2f);

        pintor.avanzar(4);
        int y = pintor.y;
        for (int fila = 0; fila < matriz.getHeight(); fila++) {
            int columna = 0;
            while (columna < matriz.getWidth()) {
                if (!matriz.get(columna, fila)) {
                    columna++;
                    continue;
                }
                int inicio = columna;
                while (columna < matriz.getWidth() && matriz.get(columna, fila)) {
                    columna++;
                }
                pintor.negro(x + (inicio + 2) * modulo, y + (fila + 2) * modulo,
                        (columna - inicio) * modulo, modulo);
            }
        }
        pintor.y = y + alto;
        pintor.avanzar(8);
        pintor.centrado("Timbre Electr\u00f3nico SII", TEXTO_CHICO, false);
        pintor.centrado("Verifique documento en www.sii.cl", TEXTO_CHICO, false);
        pintor.avanzar(6);
    }

    private static String clp(long valor) {
        return "$" + CLP.format(valor);
    }

    /** Corta un texto en lineas sin partir palabras. */
    static List<String> envolver(String texto, int ancho) {
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.isEmpty()) {
            return List.of("");
        }
        List<String> lineas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String palabra : limpio.split("\\s+")) {
            if (actual.isEmpty()) {
                actual.append(palabra);
            } else if (actual.length() + 1 + palabra.length() <= ancho) {
                actual.append(' ').append(palabra);
            } else {
                lineas.add(actual.toString());
                actual = new StringBuilder(palabra);
            }
        }
        lineas.add(actual.toString());
        return lineas;
    }

    /**
     * Pintor sobre la imagen, en coordenadas de punto del cabezal.
     *
     * <p>Todas las coordenadas son enteras y el antialias esta apagado: cada
     * trazo cae exacto en los pixeles del cabezal.
     */
    private static final class Pintor {

        private final Graphics2D g;
        private int y = 8;

        Pintor(BufferedImage imagen) {
            g = imagen.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                    RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, ANCHO, ALTO);
            g.setColor(java.awt.Color.BLACK);
        }

        void avanzar(int puntos) {
            y += puntos;
        }

        /** Caracteres que caben en el ancho util con ese cuerpo. */
        int caracteresDisponibles(int cuerpo) {
            FontMetrics fm = g.getFontMetrics(new Font(TIPOGRAFIA, Font.PLAIN, cuerpo));
            int ancho = fm.charWidth('M');
            return Math.max(8, ANCHO_UTIL / Math.max(1, ancho));
        }

        void texto(String contenido, int cuerpo, boolean centrado, boolean negrita) {
            if (contenido == null || contenido.isEmpty()) {
                return;
            }
            g.setFont(new Font(TIPOGRAFIA, negrita ? Font.BOLD : Font.PLAIN, cuerpo));
            FontMetrics fm = g.getFontMetrics();
            int ancho = fm.stringWidth(contenido);
            int x = centrado ? Math.max(0, (ANCHO - ancho) / 2) : MARGEN_IZQ;
            // La linea base queda dentro de la caja del texto; se usa la
            // ascendente para no comer el borde superior.
            int base = y + fm.getAscent();
            g.drawString(contenido, x, base);
            y += (cuerpo > TEXTO ? INTERLINEA_TITULO : cuerpo + 6) + 1;
        }

        void centrado(String contenido, int cuerpo, boolean negrita) {
            texto(contenido, cuerpo, true, negrita);
        }

        void parrafo(String contenido, int cuerpo, boolean centrado, boolean negrita) {
            for (String linea : envolver(contenido, caracteresDisponibles(cuerpo))) {
                texto(linea, cuerpo, centrado, negrita);
            }
        }

        /** Fila de dos columnas: texto a la izquierda, importe a la derecha. */
        void fila(String izquierda, String derecha, int cuerpo, boolean negrita) {
            g.setFont(new Font(TIPOGRAFIA, negrita ? Font.BOLD : Font.PLAIN, cuerpo));
            FontMetrics fm = g.getFontMetrics();
            int base = y + fm.getAscent();
            g.drawString(izquierda == null ? "" : izquierda, MARGEN_IZQ, base);
            int ancho = fm.stringWidth(derecha == null ? "" : derecha);
            g.drawString(derecha == null ? "" : derecha, ANCHO - MARGEN_DER - ancho, base);
            y += (cuerpo > TEXTO ? INTERLINEA_TITULO : cuerpo + 6) + 1;
        }

        void separador() {
            y += 4;
            negro(MARGEN_IZQ, y, ANCHO_UTIL, 1);
            y += 6;
        }

        void negro(int x, int top, int ancho, int alto) {
            g.fillRect(x, top, ancho, alto);
        }
    }
}
