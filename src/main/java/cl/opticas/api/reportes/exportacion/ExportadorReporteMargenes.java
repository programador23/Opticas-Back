package cl.opticas.api.reportes.exportacion;

import cl.opticas.api.opticas.Optica;
import cl.opticas.api.reportes.dto.ReporteMargenesDto;
import cl.opticas.api.reportes.dto.ReporteMensualDto;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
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

/** Exportacion del reporte de margenes y costos reales a Excel. */
@Component
public class ExportadorReporteMargenes {

    private static final DateTimeFormatter FECHA_CL = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private static final String[] COLUMNAS = {
            "Orden", "Cliente", "Fecha", "Estado",
            "Venta CLP", "Costo CLP", "Utilidad CLP", "Margen %"};

    public byte[] excelMensual(Optica optica, ReporteMensualDto reporte) {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Ventas mensuales");
            hoja.createRow(0).createCell(0).setCellValue(optica.getNombre() + " - Ventas mensuales");
            Row cabecera = hoja.createRow(2);
            String[] columnas = {"Mes", "Ventas CLP", "Costos CLP", "Utilidad CLP"};
            for (int i = 0; i < columnas.length; i++) {
                cabecera.createCell(i).setCellValue(columnas[i]);
            }
            CellStyle moneda = libro.createCellStyle();
            moneda.setDataFormat(libro.createDataFormat().getFormat("#,##0"));
            int numeroFila = 3;
            for (ReporteMensualDto.MesDto mes : reporte.meses()) {
                Row fila = hoja.createRow(numeroFila++);
                fila.createCell(0).setCellValue(mes.mes());
                escribirMoneda(fila, 1, mes.ventasClp(), moneda);
                escribirMoneda(fila, 2, mes.costosClp(), moneda);
                escribirMoneda(fila, 3, mes.utilidadClp(), moneda);
            }
            for (int i = 0; i < columnas.length; i++) hoja.autoSizeColumn(i);
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No fue posible generar el Excel del reporte mensual", ex);
        }
    }

    public byte[] excel(Optica optica, ReporteMargenesDto reporte) {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Margenes");

            CellStyle estiloTitulo = libro.createCellStyle();
            org.apache.poi.ss.usermodel.Font fuenteTitulo = libro.createFont();
            fuenteTitulo.setBold(true);
            fuenteTitulo.setFontHeightInPoints((short) 13);
            estiloTitulo.setFont(fuenteTitulo);

            CellStyle estiloCabecera = libro.createCellStyle();
            org.apache.poi.ss.usermodel.Font fuenteCabecera = libro.createFont();
            fuenteCabecera.setBold(true);
            estiloCabecera.setFont(fuenteCabecera);
            estiloCabecera.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            estiloCabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            estiloCabecera.setBorderBottom(BorderStyle.THIN);
            estiloCabecera.setAlignment(HorizontalAlignment.CENTER);

            CellStyle estiloMoneda = libro.createCellStyle();
            estiloMoneda.setDataFormat(libro.createDataFormat().getFormat("#,##0"));

            CellStyle estiloPorcentaje = libro.createCellStyle();
            estiloPorcentaje.setDataFormat(libro.createDataFormat().getFormat("0.0"));

            CellStyle estiloTotal = libro.createCellStyle();
            org.apache.poi.ss.usermodel.Font fuenteTotal = libro.createFont();
            fuenteTotal.setBold(true);
            estiloTotal.setFont(fuenteTotal);
            estiloTotal.setDataFormat(libro.createDataFormat().getFormat("#,##0"));
            estiloTotal.setBorderTop(BorderStyle.THIN);

            Row filaTitulo = hoja.createRow(0);
            Cell celdaTitulo = filaTitulo.createCell(0);
            celdaTitulo.setCellValue(optica.getNombre() + " - Margenes y costos reales");
            celdaTitulo.setCellStyle(estiloTitulo);

            hoja.createRow(1).createCell(0).setCellValue("RUT " + optica.getRutEmpresa()
                    + " - " + optica.getDireccion() + ", " + optica.getComuna());
            hoja.createRow(2).createCell(0).setCellValue("Periodo: "
                    + fecha(reporte.desde()) + " al " + fecha(reporte.hasta())
                    + " - Ordenes: " + reporte.cantidadOrdenes());
            hoja.createRow(3).createCell(0).setCellValue("Generado el " + fecha(LocalDate.now()));

            Row filaCabecera = hoja.createRow(5);
            for (int i = 0; i < COLUMNAS.length; i++) {
                Cell celda = filaCabecera.createCell(i);
                celda.setCellValue(COLUMNAS[i]);
                celda.setCellStyle(estiloCabecera);
            }

            int numeroFila = 6;
            List<ReporteMargenesDto.LineaMargenDto> lineas = reporte.ordenes();
            for (ReporteMargenesDto.LineaMargenDto linea : lineas) {
                Row fila = hoja.createRow(numeroFila++);
                int columna = 0;
                if (linea.numeroOrden() != null) {
                    fila.createCell(columna).setCellValue(linea.numeroOrden());
                } else {
                    fila.createCell(columna).setCellValue("");
                }
                columna++;
                fila.createCell(columna++).setCellValue(texto(linea.clienteNombre()));
                fila.createCell(columna++).setCellValue(fecha(linea.fecha()));
                fila.createCell(columna++).setCellValue(texto(linea.estado()));
                escribirMoneda(fila, columna++, linea.ventaClp(), estiloMoneda);
                escribirMoneda(fila, columna++, linea.costoClp(), estiloMoneda);
                escribirMoneda(fila, columna++, linea.utilidadClp(), estiloMoneda);
                Cell celdaMargen = fila.createCell(columna);
                celdaMargen.setCellValue(linea.margenPorcentaje());
                celdaMargen.setCellStyle(estiloPorcentaje);
            }

            Row filaTotal = hoja.createRow(numeroFila + 1);
            Cell etiquetaTotal = filaTotal.createCell(0);
            etiquetaTotal.setCellValue("TOTALES");
            etiquetaTotal.setCellStyle(estiloTotal);
            for (int i = 1; i <= 3; i++) {
                filaTotal.createCell(i).setCellStyle(estiloTotal);
            }
            escribirMoneda(filaTotal, 4, reporte.totalVentasClp(), estiloTotal);
            escribirMoneda(filaTotal, 5, reporte.totalCostosClp(), estiloTotal);
            escribirMoneda(filaTotal, 6, reporte.utilidadClp(), estiloTotal);
            Cell celdaMargenTotal = filaTotal.createCell(7);
            celdaMargenTotal.setCellValue(reporte.margenPorcentaje());
            celdaMargenTotal.setCellStyle(estiloPorcentaje);

            for (int i = 0; i < COLUMNAS.length; i++) {
                hoja.autoSizeColumn(i);
            }
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No fue posible generar el Excel del reporte de margenes", ex);
        }
    }

    private void escribirMoneda(Row fila, int columna, long valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        celda.setCellStyle(estilo);
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private String fecha(LocalDate valor) {
        return valor == null ? "" : valor.format(FECHA_CL);
    }
}
