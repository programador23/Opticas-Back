package cl.opticas.api.dte;

import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El PDF de la boleta se genera desde el <b>DTE</b> timbrado, no desde el sobre.
 *
 * <p>Era un bug real: se mandaba el sobre EnvioBOLETA a un endpoint que espera
 * un DTE. SimpleAPI respondia "There is an error in XML document (1, 45)"
 * porque el elemento raiz no era {@code DTE}, y el boton PDF nunca funciono.
 * Se comprobo contra la API real: con el DTE el endpoint avanza a procesar el
 * documento; con el sobre falla siempre en el mismo byte.
 */
class PdfDesdeDteTest {

    private final DocumentoTributarioRepositorio documentos =
            mock(DocumentoTributarioRepositorio.class);
    private final OrdenRepositorio ordenes = mock(OrdenRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final OpticaRepositorio opticas = mock(OpticaRepositorio.class);
    private final ServicioTributario tributario = mock(ServicioTributario.class);
    private final ServicioFolios folios = mock(ServicioFolios.class);
    private final ServicioCertificados certificados = mock(ServicioCertificados.class);
    private final ClienteSimpleApi clienteApi = mock(ClienteSimpleApi.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);

    private final ServicioDte servicio = new ServicioDte(documentos, ordenes, clientes,
            opticas, tributario, folios, certificados, clienteApi, pagos,
            new ServicioTimbre(), new ServicioTicketImagen());

    private static final byte[] DTE = "<DTE/>".getBytes(StandardCharsets.UTF_8);
    private static final byte[] SOBRE = "<EnvioBOLETA/>".getBytes(StandardCharsets.UTF_8);
    private static final byte[] PDF = "%PDF-1.7 ...".getBytes(StandardCharsets.UTF_8);
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 9);

    private DocumentoTributario documento;

    @BeforeEach
    void preparar() {
        documento = new DocumentoTributario();
        documento.setId(1L);
        documento.setOpticaId(10L);
        documento.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        documento.setFolio(100L);
        documento.setEstado("ENVIADO");
        documento.setTrackId("21340555");
        documento.setXmlDte(DTE);
        documento.setXmlSobre(SOBRE);
        documento.setEmitidoEn(LocalDateTime.of(2026, 12, 9, 23, 0));
        when(documentos.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(documento));
    }

    @Test
    @DisplayName("Pide el PDF con el DTE, no con el sobre")
    void usaElDte() {
        when(clienteApi.obtenerPdf(DTE, FECHA)).thenReturn(PDF);

        byte[] pdf = servicio.generarPdf(10L, 1L);

        assertThat(pdf).isEqualTo(PDF);
        verify(clienteApi).obtenerPdf(DTE, FECHA);
        // Queda cacheado: la segunda descarga no vuelve a consumir cuota.
        assertThat(documento.getPdfDte()).isEqualTo(PDF);
    }

    @Test
    @DisplayName("Nunca manda el sobre al endpoint de PDF")
    void noUsaElSobre() {
        when(clienteApi.obtenerPdf(any(), any())).thenReturn(PDF);

        servicio.generarPdf(10L, 1L);

        verify(clienteApi, never()).obtenerPdf(eq(SOBRE), any());
    }

    @Test
    @DisplayName("Un PDF ya generado no vuelve a llamar a SimpleAPI")
    void noRepiteLaLlamada() {
        documento.setPdfDte(PDF);

        assertThat(servicio.generarPdf(10L, 1L)).isEqualTo(PDF);
        verify(clienteApi, never()).obtenerPdf(any(), any());
    }

    @Test
    @DisplayName("Sin DTE guardado da un error explicable")
    void exigeDte() {
        documento.setXmlDte(null);

        assertThatThrownBy(() -> servicio.generarPdf(10L, 1L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no tiene el DTE guardado");

        verify(clienteApi, never()).obtenerPdf(any(), any());
    }

    @Test
    @DisplayName("Sin envio al SII no hay PDF que generar")
    void exigeEnvio() {
        documento.setTrackId(null);

        assertThatThrownBy(() -> servicio.generarPdf(10L, 1L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no fue enviado al SII");
    }
}
