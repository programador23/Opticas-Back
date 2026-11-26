package cl.opticas.api.recetas.exportacion;

import cl.opticas.api.opticas.Optica;
import cl.opticas.api.recetas.dto.RecetaDto;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Exportacion del Libro de Recetas para fiscalizacion SEREMI. */
@Component
public class ExportadorLibroRecetas {

    private static final DateTimeFormatter FECHA_CL = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    /** Columnas del PDF: el orden debe coincidir con ANCHOS_PDF y con el llenado de filas. */
    private static final String[] COLUMNAS_PDF = {
            "Folio", "Paciente", "RUT", "Emision", "Tipo", "Profesional",
            "OD Esf", "OD Cil", "OD Eje", "OD Add", "OD DP", "OD Alt",
            "OI Esf", "OI Cil", "OI Eje", "OI Add", "OI DP", "OI Alt",
            "Estado", "Despacho"};

    private static final float[] ANCHOS_PDF = {
            3.2f, 8.5f, 5.5f, 4.5f, 4.5f, 7.5f,
            3.2f, 3.2f, 3.0f, 3.2f, 3.0f, 3.0f,
            3.2f, 3.2f, 3.0f, 3.2f, 3.0f, 3.0f,
            4.5f, 4.5f};

    public byte[] pdf(Optica optica, List<RecetaDto> recetas) {
        Document documento = new Document(com.lowagie.text.PageSize.A4.rotate(), 20, 20, 20, 28);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            PdfWriter escritor = PdfWriter.getInstance(documento, salida);
            escritor.setPageEvent(new PieDePagina());
            documento.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
            Font subtitulo = FontFactory.getFont(FontFactory.HELVETICA, 8);
            Font encabezado = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 6);
            Font cuerpo = FontFactory.getFont(FontFactory.HELVETICA, 6);

            Paragraph encabezadoOptica = new Paragraph(optica.getNombre(), titulo);
            encabezadoOptica.setAlignment(Element.ALIGN_CENTER);
            documento.add(encabezadoOptica);

            Paragraph datos = new Paragraph(String.format(
                    "RUT %s - %s, %s - Tel. %s%nLibro de Recetas D.S. N 4/1985 - Generado el %s",
                    optica.getRutEmpresa(), optica.getDireccion(), optica.getComuna(),
                    optica.getTelefono() == null ? "-" : optica.getTelefono(), fecha(LocalDate.now())), subtitulo);
            datos.setAlignment(Element.ALIGN_CENTER);
            documento.add(datos);

            Paragraph resumen = new Paragraph("Total de registros: " + recetas.size(), subtitulo);
            resumen.setAlignment(Element.ALIGN_CENTER);
            resumen.setSpacingBefore(4);
            resumen.setSpacingAfter(6);
            documento.add(resumen);

            PdfPTable tabla = new PdfPTable(ANCHOS_PDF);
            tabla.setWidthPercentage(100);
            tabla.setHeaderRows(1);
            for (String columna : COLUMNAS_PDF) {
                PdfPCell celda = new PdfPCell(new Phrase(columna, encabezado));
                celda.setHorizontalAlignment(Element.ALIGN_CENTER);
                celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
                celda.setGrayFill(0.9f);
                celda.setPadding(2);
                tabla.addCell(celda);
            }

            for (RecetaDto receta : recetas) {
                boolean anulada = "ANULADA".equals(receta.estado());
                tabla.addCell(celda(numero(receta.folioLibro()), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(receta.clienteNombre(), cuerpo, Element.ALIGN_LEFT, anulada));
                tabla.addCell(celda(receta.clienteRut(), cuerpo, Element.ALIGN_LEFT, anulada));
                tabla.addCell(celda(fecha(receta.fechaEmision()), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(receta.tipoUso(), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(receta.profesionalNombre(), cuerpo, Element.ALIGN_LEFT, anulada));
                tabla.addCell(celda(dioptria(receta.odEsfera()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(dioptria(receta.odCilindro()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(numero(receta.odEje()), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(dioptria(receta.odAdicion()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(milimetros(receta.odDp()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(milimetros(receta.odAltura()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(dioptria(receta.oiEsfera()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(dioptria(receta.oiCilindro()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(numero(receta.oiEje()), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(dioptria(receta.oiAdicion()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(milimetros(receta.oiDp()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(milimetros(receta.oiAltura()), cuerpo, Element.ALIGN_RIGHT, anulada));
                tabla.addCell(celda(receta.estado(), cuerpo, Element.ALIGN_CENTER, anulada));
                tabla.addCell(celda(fecha(receta.fechaDespacho()), cuerpo, Element.ALIGN_CENTER, anulada));
            }
            documento.add(tabla);

            List<RecetaDto> anuladas = recetas.stream()
                    .filter(receta -> "ANULADA".equals(receta.estado()))
                    .toList();
            if (!anuladas.isEmpty()) {
                Paragraph tituloAnuladas = new Paragraph("Detalle de anulaciones", encabezado);
                tituloAnuladas.setSpacingBefore(10);
                tituloAnuladas.setSpacingAfter(3);
                documento.add(tituloAnuladas);
                for (RecetaDto receta : anuladas) {
                    documento.add(new Paragraph(String.format("Folio %s - %s - %s",
                            numero(receta.folioLibro()),
                            receta.motivoAnulacion() == null ? "sin motivo registrado" : receta.motivoAnulacion(),
                            receta.anuladaEn() == null ? "" : receta.anuladaEn().toLocalDate()), cuerpo));
                }
            }

            documento.close();
            return salida.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("No fue posible generar el PDF del libro de recetas", ex);
        }
    }

    /** Numera las paginas del PDF ("Pagina X de Y"). */
    private static final class PieDePagina extends com.lowagie.text.pdf.PdfPageEventHelper {
        private final Font fuente = FontFactory.getFont(FontFactory.HELVETICA, 7);

        @Override
        public void onEndPage(PdfWriter escritor, Document documento) {
            String texto = "Pagina " + escritor.getPageNumber();
            com.lowagie.text.pdf.ColumnText.showTextAligned(
                    escritor.getDirectContent(),
                    Element.ALIGN_CENTER,
                    new Phrase(texto, fuente),
                    (documento.left() + documento.right()) / 2,
                    documento.bottom() - 12,
                    0);
        }
    }

    public byte[] excel(Optica optica, List<RecetaDto> recetas) {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Libro de Recetas");

            CellStyle estiloTitulo = libro.createCellStyle();
            org.apache.poi.ss.usermodel.Font fuenteTitulo = libro.createFont();
            fuenteTitulo.setBold(true);
            fuenteTitulo.setFontHeightInPoints((short) 13);
            estiloTitulo.setFont(fuenteTitulo);

            Row filaTitulo = hoja.createRow(0);
            Cell celdaTitulo = filaTitulo.createCell(0);
            celdaTitulo.setCellValue(optica.getNombre() + " - Libro de Recetas D.S. N 4/1985");
            celdaTitulo.setCellStyle(estiloTitulo);

            hoja.createRow(1).createCell(0).setCellValue("RUT " + optica.getRutEmpresa()
                    + " - " + optica.getDireccion() + ", " + optica.getComuna());
            hoja.createRow(2).createCell(0).setCellValue("Generado el " + LocalDate.now()
                    + " - Registros: " + recetas.size());

            String[] columnas = {"Folio", "Paciente", "RUT paciente", "Fecha emision", "Fecha despacho",
                    "Profesional", "RUT profesional", "Tipo uso",
                    "OD Esfera", "OD Cilindro", "OD Eje", "OD Adicion", "OD DP", "OD Altura",
                    "OI Esfera", "OI Cilindro", "OI Eje", "OI Adicion", "OI DP", "OI Altura", "Estado"};
            Row filaCabecera = hoja.createRow(4);
            CellStyle estiloCabecera = libro.createCellStyle();
            org.apache.poi.ss.usermodel.Font fuenteCabecera = libro.createFont();
            fuenteCabecera.setBold(true);
            estiloCabecera.setFont(fuenteCabecera);
            for (int i = 0; i < columnas.length; i++) {
                Cell celda = filaCabecera.createCell(i);
                celda.setCellValue(columnas[i]);
                celda.setCellStyle(estiloCabecera);
            }

            int numeroFila = 5;
            CellStyle estiloDioptria = libro.createCellStyle();
            estiloDioptria.setDataFormat(libro.createDataFormat().getFormat("+0.00;-0.00;0.00"));
            CellStyle estiloMilimetros = libro.createCellStyle();
            estiloMilimetros.setDataFormat(libro.createDataFormat().getFormat("0.0"));

            for (RecetaDto receta : recetas) {
                Row fila = hoja.createRow(numeroFila++);
                int columna = 0;
                if (receta.folioLibro() != null) {
                    fila.createCell(columna).setCellValue(receta.folioLibro());
                } else {
                    fila.createCell(columna).setCellValue("");
                }
                columna++;
                fila.createCell(columna++).setCellValue(texto(receta.clienteNombre()));
                fila.createCell(columna++).setCellValue(texto(receta.clienteRut()));
                fila.createCell(columna++).setCellValue(fecha(receta.fechaEmision()));
                fila.createCell(columna++).setCellValue(fecha(receta.fechaDespacho()));
                fila.createCell(columna++).setCellValue(texto(receta.profesionalNombre()));
                fila.createCell(columna++).setCellValue(texto(receta.profesionalRut()));
                fila.createCell(columna++).setCellValue(texto(receta.tipoUso()));
                escribirDecimal(fila, columna++, receta.odEsfera(), estiloDioptria);
                escribirDecimal(fila, columna++, receta.odCilindro(), estiloDioptria);
                escribirEntero(fila, columna++, receta.odEje());
                escribirDecimal(fila, columna++, receta.odAdicion(), estiloDioptria);
                escribirDecimal(fila, columna++, receta.odDp(), estiloMilimetros);
                escribirDecimal(fila, columna++, receta.odAltura(), estiloMilimetros);
                escribirDecimal(fila, columna++, receta.oiEsfera(), estiloDioptria);
                escribirDecimal(fila, columna++, receta.oiCilindro(), estiloDioptria);
                escribirEntero(fila, columna++, receta.oiEje());
                escribirDecimal(fila, columna++, receta.oiAdicion(), estiloDioptria);
                escribirDecimal(fila, columna++, receta.oiDp(), estiloMilimetros);
                escribirDecimal(fila, columna++, receta.oiAltura(), estiloMilimetros);
                fila.createCell(columna).setCellValue(texto(receta.estado()));
            }

            for (int i = 0; i < columnas.length; i++) {
                hoja.autoSizeColumn(i);
            }
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No fue posible generar el Excel del libro de recetas", ex);
        }
    }

    private PdfPCell celda(String valor, Font fuente) {
        return celda(valor, fuente, Element.ALIGN_LEFT, false);
    }

    private PdfPCell celda(String valor, Font fuente, int alineacion, boolean anulada) {
        PdfPCell celda = new PdfPCell(new Phrase(valor == null ? "" : valor, fuente));
        celda.setHorizontalAlignment(alineacion);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celda.setPadding(2);
        if (anulada) {
            celda.setGrayFill(0.95f);
        }
        return celda;
    }

    private void escribirDecimal(Row fila, int columna, java.math.BigDecimal valor, CellStyle estilo) {
        if (valor == null) {
            fila.createCell(columna).setCellValue("");
        } else {
            Cell celda = fila.createCell(columna);
            celda.setCellValue(valor.doubleValue());
            celda.setCellStyle(estilo);
        }
    }

    private void escribirEntero(Row fila, int columna, Integer valor) {
        if (valor == null) {
            fila.createCell(columna).setCellValue("");
        } else {
            fila.createCell(columna).setCellValue(valor);
        }
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private String numero(Number valor) {
        return valor == null ? "" : String.valueOf(valor);
    }

    private String decimal(java.math.BigDecimal valor) {
        return valor == null ? "" : valor.stripTrailingZeros().toPlainString();
    }

    /** Dioptrias con signo explicito y 2 decimales: -1.25, +1.50, 0.00. */
    private String dioptria(java.math.BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        java.math.BigDecimal normalizado = valor.setScale(2, java.math.RoundingMode.HALF_UP);
        String texto = normalizado.toPlainString();
        return normalizado.signum() > 0 ? "+" + texto : texto;
    }

    /** Medidas milimetricas (DP, altura): 1 decimal, sin signo. */
    private String milimetros(java.math.BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /** Fecha en formato chileno dd-MM-yyyy. */
    private String fecha(LocalDate valor) {
        return valor == null ? "" : valor.format(FECHA_CL);
    }
}
