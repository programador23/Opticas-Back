package cl.opticas.api.dte;

import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Una boleta enviada al SII no queda aceptada en el acto: el SII responde
 * despues. Sin sincronizacion el documento se queda en ENVIADO para siempre,
 * y una boleta sin veredicto no es un documento tributario valido.
 */
class SincronizacionDteTest {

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

    @BeforeEach
    void preparar() {
        Optica optica = new Optica();
        optica.setId(10L);
        optica.setRutEmpresa("76543210-3");
        when(opticas.findById(10L)).thenReturn(Optional.of(optica));
        when(certificados.archivoDescifrado(10L)).thenReturn(new byte[]{1, 2, 3});
        when(certificados.claveDescifrada(10L)).thenReturn("demo1234");
        when(documentos.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Un DOK del SII deja la boleta en ACEPTADO")
    void dokMarcaAceptado() {
        DocumentoTributario documento = enVuelo(1L);
        when(documentos.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO"))
                .thenReturn(List.of(documento));
        when(clienteApi.consultarEstado(anyString(), anyString(), anyLong(), anyLong(),
                anyString(), anyInt(), any(), anyString(), anyString()))
                .thenReturn(new ClienteSimpleApi.EstadoEnvio("DOK", "Recibido conforme"));

        int consultados = servicio.sincronizarPendientes(null);

        assertThat(consultados).isEqualTo(1);
        assertThat(documento.getEstado()).isEqualTo("ACEPTADO");
        assertThat(documento.getRespuestaSii()).isEqualTo("Recibido conforme");
    }

    @Test
    @DisplayName("Un rechazo del SII deja la boleta en RECHAZADO")
    void rechazoMarcaRechazado() {
        DocumentoTributario documento = enVuelo(1L);
        when(documentos.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO"))
                .thenReturn(List.of(documento));
        when(clienteApi.consultarEstado(anyString(), anyString(), anyLong(), anyLong(),
                anyString(), anyInt(), any(), anyString(), anyString()))
                .thenReturn(new ClienteSimpleApi.EstadoEnvio("RCT", "Rechazado por el SII"));

        servicio.sincronizarPendientes(null);

        assertThat(documento.getEstado()).isEqualTo("RECHAZADO");
    }

    @Test
    @DisplayName("Un estado transitorio mantiene la boleta en ENVIADO para reintentar")
    void estadoTransitorioSigueEnviado() {
        DocumentoTributario documento = enVuelo(1L);
        when(documentos.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO"))
                .thenReturn(List.of(documento));
        // FAN: el SII aun no encuentra el envio. Marcarlo RECHAZADO daria por
        // perdida una boleta que solo estaba en cola.
        when(clienteApi.consultarEstado(anyString(), anyString(), anyLong(), anyLong(),
                anyString(), anyInt(), any(), anyString(), anyString()))
                .thenReturn(new ClienteSimpleApi.EstadoEnvio("FAN", "No recibido aun"));

        servicio.sincronizarPendientes(null);

        assertThat(documento.getEstado()).isEqualTo("ENVIADO");
    }

    @Test
    @DisplayName("Un fallo en un documento no detiene la sincronizacion del resto")
    void unFalloNoDetieneElResto() {
        DocumentoTributario primero = enVuelo(1L);
        DocumentoTributario segundo = enVuelo(2L);
        when(documentos.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO"))
                .thenReturn(List.of(primero, segundo));
        when(clienteApi.consultarEstado(anyString(), anyString(), eq(101L), anyLong(),
                anyString(), anyInt(), any(), anyString(), anyString()))
                .thenThrow(new RuntimeException("SimpleAPI no responde"));
        when(clienteApi.consultarEstado(anyString(), anyString(), eq(102L), anyLong(),
                anyString(), anyInt(), any(), anyString(), anyString()))
                .thenReturn(new ClienteSimpleApi.EstadoEnvio("DOK", "Recibido conforme"));

        int consultados = servicio.sincronizarPendientes(null);

        assertThat(consultados).isEqualTo(1);
        assertThat(primero.getEstado()).isEqualTo("ENVIADO");
        assertThat(segundo.getEstado()).isEqualTo("ACEPTADO");
    }

    @Test
    @DisplayName("Sin documentos en vuelo no se consulta al SII")
    void sinPendientesNoConsulta() {
        when(documentos.findByEstadoAndTrackIdIsNotNullOrderByIdAsc("ENVIADO"))
                .thenReturn(List.of());

        int consultados = servicio.sincronizarPendientes(null);

        assertThat(consultados).isZero();
        verify(clienteApi, never()).consultarEstado(anyString(), anyString(), anyLong(),
                anyLong(), anyString(), anyInt(), any(), anyString(), anyString());
    }

    @Test
    @DisplayName("La sincronizacion de una optica solo mira sus documentos")
    void filtraPorOptica() {
        when(documentos.findByOpticaIdAndEstadoAndTrackIdIsNotNullOrderByIdAsc(10L, "ENVIADO"))
                .thenReturn(List.of());

        servicio.sincronizarPendientes(10L);

        verify(documentos).findByOpticaIdAndEstadoAndTrackIdIsNotNullOrderByIdAsc(10L, "ENVIADO");
        verify(documentos, never()).findByEstadoAndTrackIdIsNotNullOrderByIdAsc(anyString());
    }

    private DocumentoTributario enVuelo(Long id) {
        DocumentoTributario documento = new DocumentoTributario();
        documento.setId(id);
        documento.setOpticaId(10L);
        documento.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        documento.setFolio(100L + id);
        documento.setEstado("ENVIADO");
        documento.setTrackId("TRACK-" + id);
        documento.setTotalClp(100000);
        documento.setReceptorRut("12345678-5");
        documento.setEmitidoEn(LocalDateTime.now());
        return documento;
    }
}
