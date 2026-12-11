package cl.opticas.api.dte;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Arma el libro de boletas en CSV para el contador.
 *
 * <p>El contador necesita los montos por documento para declarar el IVA. Se
 * exporta CSV y no Excel porque no agrega dependencias y cualquier planilla lo
 * abre. Se usa punto y coma como separador: Excel en espanol interpreta la coma
 * como separador decimal y partiria los montos en dos columnas.
 *
 * <p>Los montos van como enteros sin separador de miles, para que la planilla
 * los lea como numeros y no como texto.
 */
@Service
public class ExportadorBoletas {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private static final String SEPARADOR = ";";

    private static final String ENCABEZADO = String.join(SEPARADOR,
            "Folio", "Tipo", "Estado", "Fecha", "RUT receptor", "Receptor",
            "Neto", "IVA", "Total", "Orden", "Referencia", "Motivo anulacion");

    /**
     * @param documentos documentos a exportar, en el orden en que se listan
     * @return el CSV completo, con BOM para que Excel respete los acentos
     */
    public byte[] generar(List<DocumentoTributario> documentos) {
        StringBuilder csv = new StringBuilder();
        // BOM UTF-8: sin el, Excel en Windows abre el archivo en Latin-1 y
        // muestra los acentos y la enie como caracteres raros.
        csv.append('\uFEFF');
        csv.append(ENCABEZADO).append("\r\n");

        for (DocumentoTributario d : documentos) {
            csv.append(d.getFolio()).append(SEPARADOR);
            csv.append(nombreTipo(d.getTipoDte())).append(SEPARADOR);
            csv.append(d.getEstado()).append(SEPARADOR);
            csv.append(d.getEmitidoEn() == null ? "" : FECHA.format(d.getEmitidoEn()))
                    .append(SEPARADOR);
            csv.append(celda(d.getReceptorRut())).append(SEPARADOR);
            csv.append(celda(d.getReceptorNombre())).append(SEPARADOR);
            csv.append(d.getNetoClp()).append(SEPARADOR);
            csv.append(d.getIvaClp()).append(SEPARADOR);
            csv.append(d.getTotalClp()).append(SEPARADOR);
            csv.append(d.getOrdenId() == null ? "" : d.getOrdenId()).append(SEPARADOR);
            csv.append(d.getReferenciaFolio() == null ? ""
                    : d.getReferenciaTipoDte() + "-" + d.getReferenciaFolio()).append(SEPARADOR);
            csv.append(celda(d.getMotivoAnulacion()));
            csv.append("\r\n");
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Nombre del archivo, con la fecha para no sobrescribir exportaciones. */
    public String nombreArchivo(LocalDateTime momento) {
        return "boletas-" + DateTimeFormatter.ofPattern("yyyy-MM-dd")
                .format(momento) + ".csv";
    }

    private String nombreTipo(Integer tipoDte) {
        if (tipoDte == null) return "";
        return switch (tipoDte) {
            case DocumentoTributario.BOLETA_ELECTRONICA -> "Boleta";
            case DocumentoTributario.NOTA_CREDITO -> "Nota de credito";
            default -> "Tipo " + tipoDte;
        };
    }

    /**
     * Escapa una celda de texto.
     *
     * <p>Un nombre con punto y coma partiria la fila en dos, y uno con comillas
     * rompe el formato. Se encierra entre comillas y se duplican las internas,
     * que es lo que espera el RFC 4180.
     */
    private String celda(String valor) {
        if (valor == null || valor.isBlank()) return "";
        String limpio = valor.replace("\r", " ").replace("\n", " ").trim();
        if (limpio.contains(SEPARADOR) || limpio.contains("\"")) {
            return "\"" + limpio.replace("\"", "\"\"") + "\"";
        }
        return limpio;
    }
}
