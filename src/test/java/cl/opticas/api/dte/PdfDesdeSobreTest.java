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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El PDF de la boleta se genera desde el sobre de envio, no desde el DTE.
 *
 * <p>Era un bug real: se pasaba el XML del DTE a un endpoint que espera el
 * sobre EnvioBOLETA, asi que la descarga del PDF fallaba (o devolvia un
 * documento mal formado) y ademas consumia cuota en cada intento.
 */
class PdfDesdeSobreTest {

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
        when(documentos.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(documento));
    }

    @Test
    @DisplayName("Pide el PDF con el sobre, no con el DTE")
    void usaElSobre() {
        documento.setXmlSobre(SOBRE);
        when(clienteApi.obtenerPdf(SOBRE)).thenReturn(PDF);

        byte[] pdf = servicio.generarPdf(10L, 1L);

        assertThat(pdf).isEqualTo(PDF);
        verify(clienteApi).obtenerPdf(SOBRE);
        // Queda cacheado: la segunda descarga no vuelve a consumir cuota.
        assertThat(documento.getPdfDte()).isEqualTo(PDF);
    }

    @Test
    @DisplayName("Un PDF ya generado no vuelve a llamar a SimpleAPI")
    void noRepiteLaLlamada() {
        documento.setXmlSobre(SOBRE);
        documento.setPdfDte(PDF);

        assertThat(servicio.generarPdf(10L, 1L)).isEqualTo(PDF);
        verify(clienteApi, org.mockito.Mockito.never()).obtenerPdf(any());
    }

    @Test
    @DisplayName("Sin sobre da un error explicable, no manda el XML equivocado")
    void exigeSobre() {
        assertThatThrownBy(() -> servicio.generarPdf(10L, 1L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("sobre de envio");

        verify(clienteApi, org.mockito.Mockito.never()).obtenerPdf(any());
    }

    @Test
    @DisplayName("Sin envio al SII no hay PDF que generar")
    void exigeEnvio() {
        documento.setTrackId(null);
        documento.setXmlSobre(SOBRE);

        assertThatThrownBy(() -> servicio.generarPdf(10L, 1L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no fue enviado al SII");
    }
}