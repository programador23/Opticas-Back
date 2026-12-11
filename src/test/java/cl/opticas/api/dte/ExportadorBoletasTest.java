package cl.opticas.api.dte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El CSV lo abre el contador en Excel. Si el separador o la codificacion estan
 * mal, los montos se parten en dos columnas o los acentos salen corruptos.
 */
class ExportadorBoletasTest {

    private final ExportadorBoletas exportador = new ExportadorBoletas();

    private DocumentoTributario boleta(long folio, String receptor, long total) {
        DocumentoTributario d = new DocumentoTributario();
        d.setFolio(folio);
        d.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        d.setEstado("ACEPTADO");
        d.setEmitidoEn(LocalDateTime.of(2026, 12, 10, 17, 37));
        d.setReceptorRut("12345678-5");
        d.setReceptorNombre(receptor);
        d.setNetoClp(Math.round(total / 1.19));
        d.setIvaClp(total - Math.round(total / 1.19));
        d.setTotalClp(total);
        return d;
    }

    private String texto(byte[] csv) {
        return new String(csv, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Incluye el encabezado con las columnas del libro")
    void incluyeEncabezado() {
        String csv = texto(exportador.generar(List.of(boleta(1, "ANA LOPEZ", 39900))));

        assertThat(csv).contains("Folio;Tipo;Estado;Fecha;RUT receptor;Receptor");
        assertThat(csv).contains("Neto;IVA;Total");
    }

    @Test
    @DisplayName("Una fila por documento, con los montos sin separador de miles")
    void unaFilaPorDocumento() {
        String csv = texto(exportador.generar(List.of(
                boleta(1, "ANA LOPEZ", 39900),
                boleta(2, "MARIA GONZALEZ", 119800))));

        String[] filas = csv.split("\r\n");
        assertThat(filas).hasSize(3);
        assertThat(filas[1]).contains("1;Boleta;ACEPTADO;10-12-2026 17:37");
        assertThat(filas[1]).contains(";39900");
        assertThat(filas[2]).contains(";119800");
    }

    @Test
    @DisplayName("Empieza con BOM para que Excel respete los acentos")
    void empiezaConBom() {
        byte[] csv = exportador.generar(List.of(boleta(1, "ANA LOPEZ", 39900)));

        assertThat(csv[0]).isEqualTo((byte) 0xEF);
        assertThat(csv[1]).isEqualTo((byte) 0xBB);
        assertThat(csv[2]).isEqualTo((byte) 0xBF);
    }

    @Test
    @DisplayName("Un nombre con punto y coma no parte la fila")
    void escapaPuntoYComa() {
        String csv = texto(exportador.generar(
                List.of(boleta(1, "PEREZ; SOTO", 39900))));

        assertThat(csv).contains("\"PEREZ; SOTO\"");
        // El separador dentro de comillas no cuenta: la fila sigue teniendo
        // las 12 columnas del encabezado.
        String fila = csv.split("\r\n")[1];
        assertThat(fila.replace("\"PEREZ; SOTO\"", "PEREZ SOTO").split(";", -1))
                .hasSize(12);
    }

    @Test
    @DisplayName("Un nombre con comillas se escapa duplicandolas")
    void escapaComillas() {
        String csv = texto(exportador.generar(
                List.of(boleta(1, "OPTICA \"EL SOL\"", 39900))));

        assertThat(csv).contains("\"OPTICA \"\"EL SOL\"\"\"");
    }

    @Test
    @DisplayName("La nota de credito se distingue de la boleta")
    void distingueNotaDeCredito() {
        DocumentoTributario nota = boleta(500, "ANA LOPEZ", 39900);
        nota.setTipoDte(DocumentoTributario.NOTA_CREDITO);
        nota.setReferenciaTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        nota.setReferenciaFolio(1L);
        nota.setMotivoAnulacion("Devolucion");

        String csv = texto(exportador.generar(List.of(nota)));

        assertThat(csv).contains("Nota de credito");
        assertThat(csv).contains("39-1");
        assertThat(csv).contains("Devolucion");
    }

    @Test
    @DisplayName("Sin documentos devuelve solo el encabezado")
    void sinDocumentosSoloEncabezado() {
        String csv = texto(exportador.generar(List.of()));

        assertThat(csv.split("\r\n")).hasSize(1);
    }

    @Test
    @DisplayName("El nombre del archivo lleva la fecha")
    void nombreConFecha() {
        assertThat(exportador.nombreArchivo(LocalDateTime.of(2026, 12, 10, 17, 37)))
                .isEqualTo("boletas-2026-12-10.csv");
    }
}
