package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.pdf417.PDF417Writer;
import com.google.zxing.pdf417.encoder.Compaction;
import com.google.zxing.pdf417.encoder.Dimensions;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Convierte el timbre electronico (TED) de un DTE en el codigo PDF417 que va
 * impreso en la boleta.
 *
 * <p>El TED no lo entrega el SII: se calcula al emitir, con la llave privada
 * que viene dentro del CAF (Res. 45/2003 Primero q e Instructivo de Emision,
 * Anexo 2 A.2.2). SimpleAPI lo devuelve ya resuelto dentro del XML del DTE, en
 * un bloque {@code <TED>} que contiene el {@code <DD>} (datos del documento) y
 * el {@code <FRMT>} (la firma).
 *
 * <p>Se codifica el TED completo, tal como viene serializado, sin
 * reindentar ni reordenar: la firma se calcula sobre esa representacion
 * exacta, y cualquier variacion la invalida. Por la misma razon no se toca el
 * charset del texto antes de codificarlo.
 *
 * <h2>Requisitos normativos</h2>
 *
 * <p>La Res. Ex. SII N° 74 de 2020 (que reemplazo a la Res. 18 de 2003 para
 * boletas) exige, para la representacion impresa:
 * <ul>
 *   <li>ancho de papel de al menos 5,7 cm;</li>
 *   <li>timbre electronico de al menos 2 por 4,5 cm;</li>
 *   <li>el timbre generado a mas de 200 dpi;</li>
 *   <li>bajo el timbre, la leyenda "Timbre electronico SII" y luego la
 *       instruccion de verificacion en www.sii.cl.</li>
 * </ul>
 *
 * <p>El alto minimo es el que manda en el calculo: como el ancho esta acotado
 * por el papel, el codigo se achica en columnas hasta que su altura llega a
 * los 4,5 cm. El piso de {@link #PUNTOS_POR_MODULO} cubre el requisito de
 * resolucion.
 *
 * <h2>Por que vectorial y no una imagen</h2>
 *
 * <p>El codigo se entrega como SVG con un rectangulo por racha, no como PNG.
 * Una termica GDI rasteriza toda la pagina a la resolucion del cabezal, asi
 * que un bitmap intermedio obliga a remuestrear el codigo: cada modulo cae en
 * una cantidad fraccionaria de puntos y el lector deja de resolverlo. Con
 * vectores el rasterizador de destino dibuja los modulos a su resolucion
 * nativa, sin interpolacion.
 *
 * <p>Es el mismo criterio que usan los emisores que dibujan el timbre
 * directamente en el PDF de la boleta.
 */
@Component
public class ServicioTimbre {

    /** Etiquetas que el SII exige junto al codigo en la representacion impresa. */
    public static final String LEYENDA =
            "Timbre Electrónico S.I.I. - Verifique documento en www.sii.cl";

    /**
     * Nivel de correccion de errores del PDF417, de 0 a 8.
     *
     * <p>5 es el que pide la guia de impresion del SII para el timbre: tolera
     * que el cabezal pierda parte del codigo sin perder el TED.
     *
     * <p>Es el nivel <b>preferido</b>, no el unico: un TED largo (razon social e
     * item extensos) no cabe en la altura maxima del PDF417 con nivel 5 y el
     * codigo no se puede generar. {@link #NIVELES_CORRECCION} baja el nivel
     * hasta que el TED entra, porque una boleta sin timbre no se puede emitir.
     */
    static final int NIVEL_CORRECCION = 5;

    /**
     * Niveles de correccion que se prueban, de mayor a menor.
     *
     * <p>Se prefiere siempre el nivel mas alto que quepa: mas redundancia es
     * mas tolerancia a que el cabezal pierda parte del codigo. El nivel 5 es el
     * que pide el SII y el primero de la lista; los siguientes son el respaldo
     * para los TED que no entran con 5.
     */
    private static final int[] NIVELES_CORRECCION = {5, 4, 3, 2, 1, 0};

    /**
     * Columnas de datos del PDF417.
     *
     * <p>Las columnas son lo que define la forma del codigo: mas columnas lo
     * aplanan (mas ancho, menos alto), menos columnas lo hacen mas alto.
     *
     * <p>El limite no lo pone el gusto sino la norma. La Res. Ex. SII N° 74 de
     * 2020 exige que el timbre impreso mida <b>al menos 2 por 4,5 cm</b>. Con
     * el modulo fijado en 1 punto del cabezal, la forma del codigo es lo unico
     * que queda por elegir: el barrido busca la cantidad de columnas que deja
     * el timbre dentro de la norma y lo mas compacto posible.
     */
    private static final int COLUMNAS_MINIMAS = 10;

    /** Tope de columnas: mas alla el codigo se vuelve una franja ilegible. */
    private static final int COLUMNAS_MAXIMAS = 30;

    /**
     * Ancho maximo que puede ocupar el codigo, en milimetros.
     *
     * <p>Es el ancho util del contenido del ticket: 72 mm de papel menos los
     * margenes laterales. El timbre tiene que caber ahi sin salirse, porque el
     * cabezal termico no imprime en los 2 mm del borde derecho y las ultimas
     * columnas del codigo se pierden.
     *
     * <p>Se usa como tope, no como medida: el ancho real sale de multiplicar
     * los modulos por un numero ENTERO de puntos del cabezal. Por eso el codigo
     * casi nunca ocupa los 66 mm exactos, y esta bien: lo que importa es que
     * cada modulo caiga en la misma cantidad de puntos.
     */
    static final double ANCHO_MAXIMO_MM = 66.0;

    /**
     * Alto minimo del timbre impreso, en milimetros.
     *
     * <p>La Res. Ex. SII N° 74 de 2020 fija el timbre en <b>2 por 4,5 cm</b>:
     * 2 cm por el lado corto y 4,5 cm por el largo. El codigo es apaisado, asi
     * que el lado corto es el alto y el largo es el ancho (ver
     * {@link #ANCHO_MINIMO_MM}).
     *
     * <p>Es un minimo, no un objetivo: un timbre de 57 mm de alto se come media
     * boleta. Lo que se busca es el codigo mas compacto que siga cumpliendo.
     */
    static final double ALTO_MINIMO_MM = 20.0;

    /**
     * Ancho minimo del timbre impreso, en milimetros.
     *
     * <p>Es el lado largo de los 2 por 4,5 cm de la Res. Ex. SII N° 74 de 2020.
     * Se exige de forma explicita porque el barrido de columnas tiende a
     * aplanar el codigo hasta dejarlo angosto: un PDF417 de 30 mm de ancho
     * decodifica en laboratorio, pero no cumple la norma.
     */
    static final double ANCHO_MINIMO_MM = 45.0;

    /**
     * Alto maximo del timbre impreso, en milimetros.
     *
     * <p>La Res. Ex. SII N° 22 de 2016 admite hasta 4 por 9 cm. Pasado ese
     * alto el codigo deja de ser un timbre y se come la boleta.
     */
    static final double ALTO_MAXIMO_MM = 90.0;

    /**
     * Puntos del cabezal que ocupa cada modulo del codigo, como minimo.
     *
     * <p>Es la constante que decide si el timbre se ve nitido o borroso, y no
     * es un detalle estetico: un modulo de 1,714 puntos (lo que resulta de
     * repartir 66,7 mm entre 311 modulos) obliga al cabezal a redondear cada
     * barra a 1 o 2 puntos de forma irregular. El codigo decodifica en
     * laboratorio, pero impreso se ve gris y el lector de mano no lo resuelve.
     *
     * <p>El valor real no es fijo: {@link #generarDesde} toma el mayor numero
     * ENTERO de puntos que quepa en {@link #ANCHO_MAXIMO_MM}. Para un TED de
     * boleta eso da 1 punto por modulo, que es la resolucion nativa del cabezal
     * y por lo tanto el trazo mas nitido posible. Este piso solo impide que el
     * codigo se encoja por debajo de la resolucion del cabezal.
     */
    private static final int PUNTOS_POR_MODULO = 1;

    /**
     * Resolucion del cabezal de la termica de 80 mm, en puntos por pulgada.
     *
     * <p>El ancho del codigo se fija en un numero ENTERO de puntos de esta
     * resolucion, y de ahi sale el tamaño del modulo. Es lo que garantiza que
     * cada barra caiga siempre en la misma cantidad de puntos.
     */
    static final int DPI_CABEZAL = 203;

    /**
     * Modulo minimo aceptable, en milimetros.
     *
     * <p>Es el que resulta de {@link #PUNTOS_POR_MODULO} puntos a
     * {@link #DPI_CABEZAL}. Se expone para que las pruebas puedan verificar
     * que el timbre nunca baja de ahi.
     */
    static final double MODULO_MINIMO_MM = PUNTOS_POR_MODULO * 25.4 / DPI_CABEZAL;

    /** Margen de silencio alrededor del codigo, en modulos. */
    private static final int SILENCIO_MODULOS = 2;

    /**
     * Compactaciones que se prueban, en orden de preferencia.
     *
     * <p>BYTE es la mas directa y la que deja el codigo mas compacto para un
     * TED corto. AUTO entra como respaldo para los TED largos: elige el modo
     * por segmento y sube el techo de ~1.035 a ~1.206 caracteres, que es lo que
     * necesita una boleta con razon social e item largos.
     *
     * <p>Cambiar la compactacion no invalida nada: la firma FRMT se calcula
     * sobre el TED serializado, no sobre su representacion en el PDF417.
     */
    private static final Compaction[] COMPACTACIONES = {
            Compaction.BYTE, Compaction.AUTO
    };

    /**
     * @param svg     codigo como SVG, un rectangulo por racha
     * @param xml     TED serializado tal como venia en el DTE
     * @param modulos ancho del codigo en modulos
     * @param filas   alto del codigo en modulos
     * @param anchoMm ancho fisico que debe ocupar al imprimirse
     * @param altoMm  alto fisico que debe ocupar al imprimirse
     */
    public record Timbre(String svg, String xml, int modulos, int filas,
                         double anchoMm, double altoMm) {
    }

    /**
     * Codigo listo para dibujar en un PDF.
     *
     * <p>Se entrega la matriz de modulos y cuantos puntos del cabezal ocupa
     * cada uno, no un SVG: el PDF dibuja cada racha como un rectangulo en
     * coordenadas enteras de punto, asi que el cabezal no remuestrea nada. Es
     * la diferencia entre un timbre nitido y uno gris.
     */
    public record Codigo(BitMatrix matriz, int puntosPorModulo) {

        /** Ancho total, incluido el margen de silencio, en puntos del cabezal. */
        public int anchoDots() {
            return (matriz.getWidth() + SILENCIO_MODULOS * 2) * puntosPorModulo;
        }

        /** Alto total, incluido el margen de silencio, en puntos del cabezal. */
        public int altoDots() {
            return (matriz.getHeight() + SILENCIO_MODULOS * 2) * puntosPorModulo;
        }
    }

    /** Resultado del barrido: la matriz elegida y el tamaño de su modulo. */
    private record Seleccion(BitMatrix matriz, int puntosPorModulo,
                             double anchoMm, double altoMm) {
    }

    /**
     * Extrae el bloque TED del XML del DTE y lo devuelve como SVG.
     *
     * @param xmlDte XML del DTE timbrado, tal como lo entrego SimpleAPI
     */
    public Timbre generar(byte[] xmlDte) {
        String ted = tedDe(xmlDte);
        return timbreDe(seleccionar(ted), ted);
    }

    /**
     * Devuelve el codigo como matriz de modulos, para dibujarlo en un PDF.
     *
     * <p>Es el camino que usa el ticket impreso: el PDF dibuja cada modulo en
     * puntos enteros del cabezal, sin pasar por el rasterizador del navegador.
     */
    public Codigo codigo(byte[] xmlDte) {
        Seleccion seleccion = seleccionar(tedDe(xmlDte));
        return new Codigo(seleccion.matriz(), seleccion.puntosPorModulo());
    }

    /**
     * Codigo a partir del TED ya extraido.
     *
     * <p>Lo usa la vista previa: ahi no hay un DTE firmado, solo un TED de
     * muestra, y el tamaño del timbre depende del largo del contenido.
     */
    public Codigo codigoDesdeTed(String ted) {
        Seleccion seleccion = seleccionar(ted);
        return new Codigo(seleccion.matriz(), seleccion.puntosPorModulo());
    }

    private static String tedDe(byte[] xmlDte) {
        if (xmlDte == null || xmlDte.length == 0) {
            throw ApiException.conflicto(
                    "El documento no tiene el XML timbrado. Vuelva a emitir la boleta.");
        }
        // El XML del SII declara ISO-8859-1. Decodificarlo como UTF-8 convierte
        // cada byte alto en dos caracteres, y el TED resultante ya no calza con
        // el que el SII firmo: el timbre impreso dejaria de verificar. Se
        // respeta la declaracion del prologo.
        return extraerTed(ClienteSimpleApi.decodificar(xmlDte));
    }

    private Timbre timbreDe(Seleccion seleccion, String ted) {
        double moduloMm = seleccion.puntosPorModulo() * 25.4 / DPI_CABEZAL;
        return new Timbre(aSvg(seleccion.matriz(), moduloMm), ted,
                seleccion.matriz().getWidth(), seleccion.matriz().getHeight(),
                seleccion.anchoMm(), seleccion.altoMm());
    }

    Timbre generarDesde(String ted) {
        return timbreDe(seleccionar(ted), ted);
    }

    private Seleccion seleccionar(String ted) {
        // El conflicto que hay que resolver es este: a 2 puntos por modulo el
        // codigo de una boleta mide ~69 mm de ancho y hasta 69 mm de alto, o
        // sea se come el papel; a 1 punto mide ~35 mm y queda por debajo del
        // minimo legal de 4,5 cm. Ninguno de los dos sirve.
        //
        // La salida no es fijar el tamaño del modulo sino elegirlo junto con la
        // cantidad de columnas. Mas columnas ensanchan el codigo y lo aplanan
        // sin cambiar el tamaño del modulo; mas puntos por modulo agrandan todo
        // proporcionalmente. Se prueban las dos cosas y se elige el timbre mas
        // compacto que siga cumpliendo la norma.
        BitMatrix mejor = null;
        int mejorPuntos = 0;
        double mejorAnchoMm = 0;
        double mejorAltoMm = 0;

        for (int nivel : NIVELES_CORRECCION) {
            for (int columnas = COLUMNAS_MINIMAS; columnas <= COLUMNAS_MAXIMAS; columnas++) {
                for (Compaction compactacion : COMPACTACIONES) {
                    BitMatrix candidata;
                    try {
                        candidata = codificar(ted, columnas, compactacion, nivel);
                    } catch (ColumnasNoViables ex) {
                        continue;
                    }
                    int anchoTotal = candidata.getWidth() + SILENCIO_MODULOS * 2;
                    int altoTotal = candidata.getHeight() + SILENCIO_MODULOS * 2;

                    // El modulo se fija en puntos ENTEROS del cabezal, no en
                    // milimetros. Es la unica forma de que cada barra caiga siempre
                    // en la misma cantidad de puntos: con un ancho fraccionario el
                    // cabezal redondea unas barras a 1 punto y otras a 2, y el
                    // codigo sale gris aunque decodifique.
                    int puntosMaximos = (int) Math.floor(
                            ANCHO_MAXIMO_MM * DPI_CABEZAL / 25.4 / anchoTotal);

                    // Se prueban todos los tamaños de modulo posibles, del mas
                    // grande al minimo. Un TED corto necesita 2 puntos para llegar
                    // al ancho legal; uno largo ya lo alcanza con 1 y asi ocupa la
                    // mitad de papel.
                    for (int puntos = puntosMaximos; puntos >= PUNTOS_POR_MODULO; puntos--) {
                        double moduloMm = puntos * 25.4 / DPI_CABEZAL;
                        double anchoMm = anchoTotal * moduloMm;
                        double altoMm = altoTotal * moduloMm;

                        // La norma manda en las dos direcciones: el lado largo del
                        // timbre no puede bajar de 4,5 cm ni el corto de 2 cm. Un
                        // codigo que decodifica pero mide 30 mm de ancho no es un
                        // timbre valido.
                        if (anchoMm < ANCHO_MINIMO_MM
                                || altoMm < ALTO_MINIMO_MM
                                || altoMm > ALTO_MAXIMO_MM) {
                            continue;
                        }
                        if (mejor != null && !esMejor(altoMm, anchoMm, mejorAltoMm, mejorAnchoMm)) {
                            continue;
                        }
                        mejor = candidata;
                        mejorPuntos = puntos;
                        mejorAnchoMm = anchoMm;
                        mejorAltoMm = altoMm;
                    }
                }
            }
            // Se queda con el nivel de correccion mas alto que produzca un
            // timbre valido: bajar de nivel es una concesion, no una mejora.
            if (mejor != null) {
                break;
            }
        }

        if (mejor == null) {
            throw ApiException.conflicto(
                    "El timbre electronico no entra en la termica de 80 mm: el codigo "
                            + "necesita modulos de menos de "
                            + String.format(Locale.ROOT, "%.2f", MODULO_MINIMO_MM)
                            + " mm. Imprima la boleta en una impresora de mayor ancho.");
        }

        return new Seleccion(mejor, mejorPuntos, mejorAnchoMm, mejorAltoMm);
    }

    /**
     * Decide si una candidata es mejor que la que ya se eligio.
     *
     * <p>El criterio es el <b>tamaño</b>, no la legibilidad: todas las
     * candidatas que llegan hasta aca tienen el modulo en puntos enteros del
     * cabezal, asi que todas se imprimen nitidas. Lo que queda por decidir es
     * cual ocupa menos papel.
     *
     * <p>Se prefiere el menor alto y, entre las que empatan, el menor ancho. El
     * alto es lo que se come la boleta: un timbre de 57 mm deja media hoja sin
     * texto, mientras que uno de 20 mm deja la boleta completa. Este es el
     * criterio que resuelve el sintoma que reporto el usuario.
     */
    private static boolean esMejor(double altoMm, double anchoMm,
                                   double mejorAltoMm, double mejorAnchoMm) {
        if (altoMm != mejorAltoMm) {
            return altoMm < mejorAltoMm;
        }
        return anchoMm < mejorAnchoMm;
    }

    /**
     * Recorta el elemento {@code <TED>...</TED>} sin tocar su contenido.
     *
     * <p>Se busca por texto y no con un parser DOM a proposito: un parser
     * reescribe los atributos y el espacio en blanco, y la firma FRMT deja de
     * calzar. El XML de SimpleAPI viene en una sola linea.
     */
    static String extraerTed(String xml) {
        int inicio = xml.indexOf("<TED");
        if (inicio < 0) {
            throw ApiException.conflicto(
                    "El XML del DTE no trae el timbre electronico (TED).");
        }
        int fin = xml.indexOf("</TED>", inicio);
        if (fin < 0) {
            throw ApiException.conflicto("El timbre electronico (TED) esta incompleto.");
        }
        return xml.substring(inicio, fin + "</TED>".length());
    }

    /**
     * Codifica el TED en una matriz de modulos.
     *
     * <p>Se usa {@link PDF417Writer} porque es el que ZXing decodifica de forma
     * confiable: el codificador de bajo nivel genera matrices que su propio
     * lector no siempre resuelve. El writer ajusta las dimensiones a multiplos
     * de modulo, asi que el ancho de la matriz ya es un numero exacto de
     * modulos, que es justo lo que se necesita para fijar el tamano fisico.
     */
    private BitMatrix codificar(String ted, int columnas, Compaction compactacion, int nivel) {
        Map<EncodeHintType, Object> pistas = new EnumMap<>(EncodeHintType.class);
        // El TED ya es un String con los caracteres del XML. Se declara el
        // charset y se le pasa tal cual: convertir sus bytes a ISO-8859-1 antes
        // de codificar duplicaria cada caracter no ASCII (la ñ pasaria de 0xD1
        // a 0xC3 0x91) y el timbre impreso dejaria de calzar con el que firmo
        // el SII.
        pistas.put(EncodeHintType.CHARACTER_SET, "ISO-8859-1");
        // Sin margen: el margen de silencio lo pone el propio SVG.
        pistas.put(EncodeHintType.MARGIN, 0);
        pistas.put(EncodeHintType.PDF417_COMPACT, Boolean.FALSE);
        pistas.put(EncodeHintType.PDF417_COMPACTION, compactacion);
        pistas.put(EncodeHintType.ERROR_CORRECTION, nivel);
        pistas.put(EncodeHintType.PDF417_DIMENSIONS,
                new Dimensions(columnas, columnas, 1, 200));

        try {
            return new PDF417Writer().encode(
                    ted,
                    BarcodeFormat.PDF_417,
                    1,
                    1,
                    pistas);
        } catch (WriterException | RuntimeException ex) {
            // Con pocas columnas el TED no entra en la altura maxima de filas.
            // No es un error: el bucle de generarDesde simplemente descarta esa
            // combinacion y prueba con otra.
            //
            // El catch de RuntimeException no es de mas: el encoder de ZXing
            // lanza ArrayIndexOutOfBounds con ciertas combinaciones de
            // compactacion AUTO y cantidad de columnas. Es un bug de la
            // libreria, no una condicion de nuestro dato, y la respuesta
            // correcta es la misma: descartar esa combinacion.
            throw new ColumnasNoViables();
        }
    }

    /** Señal interna: esa cantidad de columnas no puede representar el TED. */
    private static final class ColumnasNoViables extends RuntimeException {
        ColumnasNoViables() {
            super(null, null, false, false);
        }
    }

    /**
     * Dibuja la matriz como SVG: un solo {@code <path>} con un trazo por racha.
     *
     * <p>Un {@code <rect>} por racha daria 16.000 elementos y ~700 KB, demasiado
     * para embeberlo en el ticket. Cada racha se emite como una linea horizontal
     * de una unidad de alto con {@code stroke-width="1"}: ocupa el mismo area
     * que el rectangulo y el path entero pesa una cuarta parte.
     *
     * <p>{@code shape-rendering="crispEdges"} es obligatorio: un borde suavizado
     * es exactamente lo que impide leer el codigo.
     *
     * <p>El viewBox va en modulos, asi que el tamaño fisico se fija con
     * {@code width}/{@code height} en mm y la geometria se escala sola, sin
     * perder la alineacion de los modulos.
     */
    private String aSvg(BitMatrix matriz, double moduloMm) {
        int modulos = matriz.getWidth();
        int filas = matriz.getHeight();
        int anchoTotal = modulos + SILENCIO_MODULOS * 2;
        int altoTotal = filas + SILENCIO_MODULOS * 2;

        StringBuilder trazos = new StringBuilder(65536);
        for (int y = 0; y < filas; y++) {
            // El trazo se centra en la fila: con stroke-width 1 cubre y..y+1.
            String linea = String.valueOf(y + SILENCIO_MODULOS);
            int x = 0;
            int anterior = 0;
            boolean primera = true;
            while (x < modulos) {
                if (!matriz.get(x, y)) {
                    x++;
                    continue;
                }
                int inicio = x;
                while (x < modulos && matriz.get(x, y)) {
                    x++;
                }
                int ancho = x - inicio;
                if (primera) {
                    trazos.append('M').append(inicio + SILENCIO_MODULOS).append(' ')
                            .append(linea).append(".5h").append(ancho);
                    primera = false;
                } else {
                    trazos.append('m').append(inicio + SILENCIO_MODULOS - anterior)
                            .append(" 0h").append(ancho);
                }
                anterior = inicio + SILENCIO_MODULOS + ancho;
            }
        }

        // El modulo ya viene en puntos enteros del cabezal, asi que este
        // redondeo es una red de seguridad contra el error de coma flotante al
        // ir y volver de milimetros: sin el, un ancho de 279,99999 mm se
        // imprimiria como 279 puntos y volveria a introducir el redondeo
        // irregular que se quiere evitar.
        int puntosAncho = Math.max(1, (int) Math.round(anchoTotal * moduloMm * DPI_CABEZAL / 25.4));
        double anchoMm = puntosAncho * 25.4 / DPI_CABEZAL;
        // El alto se deriva del mismo modulo para no deformar los modulos: si se
        // estirara el alto por separado, las barras quedarian mas altas que
        // anchas y el lector perderia la relacion de aspecto.
        double moduloRealMm = anchoMm / anchoTotal;
        double altoMm = altoTotal * moduloRealMm;

        return new StringBuilder(trazos.length() + 256)
                .append("<svg xmlns=\"http://www.w3.org/2000/svg\" ")
                .append("viewBox=\"0 0 ").append(anchoTotal).append(' ').append(altoTotal).append("\" ")
                .append("width=\"").append(mm(anchoMm)).append("mm\" ")
                .append("height=\"").append(mm(altoMm)).append("mm\" ")
                .append("shape-rendering=\"crispEdges\" ")
                .append("preserveAspectRatio=\"none\">")
                .append("<rect width=\"").append(anchoTotal).append("\" height=\"").append(altoTotal)
                .append("\" fill=\"#fff\"/>")
                .append("<path fill=\"none\" stroke=\"#000\" stroke-width=\"1\" d=\"")
                .append(trazos)
                .append("\"/></svg>")
                .toString();
    }

    private static String mm(double valor) {
        return String.format(Locale.ROOT, "%.2f", valor);
    }
}
