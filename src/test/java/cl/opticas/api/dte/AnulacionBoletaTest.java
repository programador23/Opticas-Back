package cl.opticas.api.dte;

import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnulacionBoletaTest {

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

    private DocumentoTributario boleta;

    @BeforeEach
    void preparar() {
        boleta = new DocumentoTributario();
        boleta.setId(1L);
        boleta.setOpticaId(10L);
        boleta.setOrdenId(5L);
        boleta.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        boleta.setFolio(100L);
        boleta.setEstado("ACEPTADO");
        boleta.setNetoClp(84034);
        boleta.setIvaClp(15966);
        boleta.setTotalClp(100000);
        boleta.setReceptorRut("12345678-5");
        boleta.setReceptorNombre("Cliente Prueba");

        when(documentos.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(boleta));
        when(documentos.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tributario.datosObligatorios(10L)).thenReturn(new DatosTributarios());
        when(opticas.findById(10L)).thenReturn(Optional.of(new Optica()));
        when(folios.reservarSiguiente(10L, DocumentoTributario.NOTA_CREDITO)).thenReturn(500L);
        when(folios.disponibles(10L, DocumentoTributario.NOTA_CREDITO)).thenReturn(10L);
        when(folios.cafVigente(10L, DocumentoTributario.NOTA_CREDITO)).thenReturn(new byte[]{1});
        when(certificados.archivoDescifrado(10L)).thenReturn(new byte[]{1});
        when(certificados.claveDescifrada(10L)).thenReturn("clave");
        when(clienteApi.generarDte(anyString(), any(), any())).thenReturn("<DTE/>");
        when(clienteApi.generarSobre(anyString(), any(), any())).thenReturn("<EnvioBOLETA/>");
        when(clienteApi.enviarAlSii(any(), anyString(), anyString(), any())).thenReturn("track-123");
    }

    @Test
    @DisplayName("Anular una boleta aceptada emite una nota de credito")
    void anulaBoletaAceptada() {
        var nota = servicio.anular(10L, 1L, "Error en el monto");

        assertThat(nota.tipoDte()).isEqualTo(DocumentoTributario.NOTA_CREDITO);
        assertThat(nota.folio()).isEqualTo(500L);
        assertThat(nota.referenciaTipoDte()).isEqualTo(DocumentoTributario.BOLETA_ELECTRONICA);
        assertThat(nota.referenciaFolio()).isEqualTo(100L);
        assertThat(nota.motivoAnulacion()).isEqualTo("Error en el monto");
        assertThat(nota.estado()).isEqualTo("ENVIADO");
    }

    @Test
    @DisplayName("La nota de credito no hereda la orden de la boleta")
    void laNotaNoHeredaLaOrden() {
        servicio.anular(10L, 1L, "Error en el monto");

        // El indice unico ux_documentos_orden_vigente admite una sola fila
        // vigente por orden. La boleta original sigue vigente como ANULADO,
        // asi que la nota debe quedar sin orden_id o la insercion falla.
        var guardada = capturarNota();
        assertThat(guardada.getOrdenId()).isNull();
        assertThat(guardada.getReferenciaTipoDte())
                .isEqualTo(DocumentoTributario.BOLETA_ELECTRONICA);
        assertThat(guardada.getReferenciaFolio()).isEqualTo(100L);
    }

    private DocumentoTributario capturarNota() {
        var captor = org.mockito.ArgumentCaptor.forClass(DocumentoTributario.class);
        verify(documentos, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getAllValues().stream()
                .filter(d -> d.getTipoDte() == DocumentoTributario.NOTA_CREDITO)
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("La boleta original queda marcada como anulada")
    void marcaLaBoletaOriginal() {
        servicio.anular(10L, 1L, "Error en el monto");

        assertThat(boleta.getEstado()).isEqualTo("ANULADO");
    }

    @Test
    @DisplayName("La nota de credito conserva los montos de la boleta")
    void conservaLosMontos() {
        var nota = servicio.anular(10L, 1L, "Devolucion");

        assertThat(nota.netoClp()).isEqualTo(84034);
        assertThat(nota.ivaClp()).isEqualTo(15966);
        assertThat(nota.totalClp()).isEqualTo(100000);
    }

    @Test
    @DisplayName("Sin motivo no se anula")
    void exigeMotivo() {
        assertThatThrownBy(() -> servicio.anular(10L, 1L, "  "))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("motivo");

        verify(clienteApi, never()).generarDte(anyString(), any(), any());
    }

    @Test
    @DisplayName("Una boleta ya anulada no se anula de nuevo")
    void noAnulaDosVeces() {
        boleta.setEstado("ANULADO");

        assertThatThrownBy(() -> servicio.anular(10L, 1L, "Otra vez"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ya fue anulada");
    }

    @Test
    @DisplayName("Solo se anula una boleta aceptada por el SII")
    void exigeEstadoAceptado() {
        boleta.setEstado("ENVIADO");

        assertThatThrownBy(() -> servicio.anular(10L, 1L, "Error"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("aceptada por el SII");
    }

    @Test
    @DisplayName("Una nota de credito no se puede anular")
    void noAnulaUnaNotaDeCredito() {
        boleta.setTipoDte(DocumentoTributario.NOTA_CREDITO);

        assertThatThrownBy(() -> servicio.anular(10L, 1L, "Error"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Solo se pueden anular boletas");
    }

    @Test
    @DisplayName("Si ya existe una nota vigente no se emite otra")
    void noDuplicaLaNota() {
        DocumentoTributario existente = new DocumentoTributario();
        existente.setFolio(499L);
        when(documentos.findFirstByOpticaIdAndReferenciaTipoDteAndReferenciaFolioAndEstadoNot(
                10L, DocumentoTributario.BOLETA_ELECTRONICA, 100L, "RECHAZADO"))
                .thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> servicio.anular(10L, 1L, "Error"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("ya tiene una nota de credito");
    }

    @Test
    @DisplayName("Sin CAF tipo 61 avisa antes de reservar el folio")
    void sinCafNotaCreditoNoReservaFolio() {
        when(folios.disponibles(10L, DocumentoTributario.NOTA_CREDITO)).thenReturn(0L);

        assertThatThrownBy(() -> servicio.anular(10L, 1L, "Error"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("No hay folios de nota de credito");

        verify(folios, never()).reservarSiguiente(anyLong(), anyInt());
    }

    @Test
    @DisplayName("El JSON de la nota referencia el folio original")
    void jsonReferenciaElOriginal() {
        servicio.anular(10L, 1L, "Error en el monto");

        var capturado = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(clienteApi).generarDte(capturado.capture(), any(), any());
        String json = capturado.getValue();

        assertThat(json).contains("\"TipoDTE\":61");
        assertThat(json).contains("\"Folio\":500");
        assertThat(json).contains("\"TipoDocumento\":\"39\"");
        assertThat(json).contains("\"Folio\":100");
        assertThat(json).contains("\"Codigo\":1");
        assertThat(json).contains("Error en el monto");
    }
}
