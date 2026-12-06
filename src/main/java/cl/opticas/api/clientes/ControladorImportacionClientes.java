package cl.opticas.api.clientes;

import cl.opticas.api.auth.ContextoOptica;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;

/**
 * Importacion de clientes desde Excel.
 *
 * <p>Dos pasos: {@code /previsualizar} valida y muestra el resumen sin escribir
 * nada, y {@code /importar} escribe solo si el archivo esta limpio.
 */
@RestController
@RequestMapping("/api/clientes/importar")
public class ControladorImportacionClientes {

    private final ServicioImportacionClientes servicio;
    private final ContextoOptica contextoOptica;

    public ControladorImportacionClientes(ServicioImportacionClientes servicio,
                                          ContextoOptica contextoOptica) {
        this.servicio = servicio;
        this.contextoOptica = contextoOptica;
    }

    @PostMapping(value = "/previsualizar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ServicioImportacionClientes.ResumenImportacion previsualizar(
            @RequestParam("archivo") MultipartFile archivo) {
        contextoOptica.exigirAdmin();
        return servicio.previsualizar(contextoOptica.opticaId(), archivo);
    }

    @PostMapping(value = "/confirmar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ServicioImportacionClientes.ResultadoImportacion confirmar(
            @RequestParam("archivo") MultipartFile archivo) {
        contextoOptica.exigirAdmin();
        return servicio.importar(contextoOptica.opticaId(), archivo);
    }

    /** Plantilla con las columnas esperadas y una fila de ejemplo. */
    @GetMapping("/plantilla")
    public ResponseEntity<byte[]> plantilla() {
        contextoOptica.exigirAdmin();
        try (Workbook libro = new XSSFWorkbook();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            Sheet hoja = libro.createSheet("Clientes");
            CellStyle negrita = libro.createCellStyle();
            Font fuente = libro.createFont();
            fuente.setBold(true);
            negrita.setFont(fuente);

            String[] columnas = {"RUT", "Nombre", "Teléfono", "Email", "Notas"};
            Row cabecera = hoja.createRow(0);
            for (int i = 0; i < columnas.length; i++) {
                var celda = cabecera.createCell(i);
                celda.setCellValue(columnas[i]);
                celda.setCellStyle(negrita);
                hoja.setColumnWidth(i, 22 * 256);
            }

            Row ejemplo = hoja.createRow(1);
            ejemplo.createCell(0).setCellValue("12345678-5");
            ejemplo.createCell(1).setCellValue("María González Pérez");
            ejemplo.createCell(2).setCellValue("+56912345678");
            ejemplo.createCell(3).setCellValue("maria@correo.cl");
            ejemplo.createCell(4).setCellValue("Prefiere contacto por WhatsApp");

            libro.write(salida);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"plantilla-clientes.xlsx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(salida.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("No fue posible generar la plantilla", ex);
        }
    }
}
