package cl.opticas.api.dte;

import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El listado de boletas se filtra por estado y tipo de documento. Sin filtros
 * debe seguir devolviendo el historico completo: es la vista por defecto.
 */
class ListadoDocumentosTest {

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
        boleta.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        boleta.setFolio(100L);
        boleta.setEstado("ACEPTADO");
        boleta.setEmitidoEn(LocalDateTime.now());
    }

    private void responder(Page<DocumentoTributario> pagina) {
        when(documentos.findByOpticaIdOrderByEmitidoEnDesc(eq(10L), any(Pageable.class)))
                .thenReturn(pagina);
        when(documentos.findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
                eq(10L), any(), any(Pageable.class))).thenReturn(pagina);
        when(documentos.findByOpticaIdAndTipoDteOrderByEmitidoEnDesc(
                eq(10L), any(), any(Pageable.class))).thenReturn(pagina);
        when(documentos.findByOpticaIdAndEstadoAndTipoDteOrderByEmitidoEnDesc(
                eq(10L), any(), any(), any(Pageable.class))).thenReturn(pagina);
    }

    @Test
    @DisplayName("Sin filtros devuelve el historico completo")
    void sinFiltrosDevuelveTodo() {
        responder(new PageImpl<>(List.of(boleta)));

        var resultado = servicio.listar(10L, 0, 20);

        assertThat(resultado.contenido()).hasSize(1);
        verify(documentos).findByOpticaIdOrderByEmitidoEnDesc(eq(10L), any(Pageable.class));
        verify(documentos, never()).findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
                any(), any(), any());
    }

    @Test
    @DisplayName("Filtra por estado")
    void filtraPorEstado() {
        responder(new PageImpl<>(List.of(boleta)));

        servicio.listar(10L, 0, 20, "RECHAZADO", null);

        verify(documentos).findByOpticaIdAndEstadoOrderByEmitidoEnDesc(
                eq(10L), eq("RECHAZADO"), any(Pageable.class));
    }

    @Test
    @DisplayName("Filtra por tipo de documento")
    void filtraPorTipo() {
        responder(new PageImpl<>(List.of(boleta)));

        servicio.listar(10L, 0, 20, null, DocumentoTributario.NOTA_CREDITO);

        verify(documentos).findByOpticaIdAndTipoDteOrderByEmitidoEnDesc(
                eq(10L), eq(DocumentoTributario.NOTA_CREDITO), any(Pageable.class));
    }

    @Test
    @DisplayName("Filtra por estado y tipo a la vez")
    void filtraPorAmbos() {
        responder(new PageImpl<>(List.of(boleta)));

        servicio.listar(10L, 0, 20, "ACEPTADO", DocumentoTributario.BOLETA_ELECTRONICA);

        verify(documentos).findByOpticaIdAndEstadoAndTipoDteOrderByEmitidoEnDesc(
                eq(10L), eq("ACEPTADO"), eq(DocumentoTributario.BOLETA_ELECTRONICA),
                any(Pageable.class));
    }

    @Test
    @DisplayName("Un estado en blanco se trata como sin filtro")
    void estadoEnBlancoNoFiltra() {
        responder(new PageImpl<>(List.of(boleta)));

        servicio.listar(10L, 0, 20, "   ", null);

        verify(documentos).findByOpticaIdOrderByEmitidoEnDesc(eq(10L), any(Pageable.class));
    }
}
