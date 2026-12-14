package cl.opticas.api.dte;

import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El ticket de una venta no puede llevar el folio ni el timbre de otra.
 *
 * <p>El endpoint recibe la orden y el documento por separado. Sin validar que
 * el documento pertenezca a la orden, un {@code documentoId} ajeno imprimia
 * una boleta con el timbre de otra venta.
 */
class TicketDeOtraOrdenTest {

    private final DocumentoTributarioRepositorio documentos =
            mock(DocumentoTributarioRepositorio.class);
    private final OrdenRepositorio ordenes = mock(OrdenRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final OpticaRepositorio opticas = mock(OpticaRepositorio.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final ServicioTicketImagen imagenes = mock(ServicioTicketImagen.class);

    private final ServicioDte servicio = new ServicioDte(documentos, ordenes, clientes,
            opticas, mock(ServicioTributario.class), mock(ServicioFolios.class),
            mock(ServicioCertificados.class), mock(ClienteSimpleApi.class), pagos,
            new ServicioTimbre(), imagenes);

    @BeforeEach
    void preparar() {
        Orden orden = new Orden();
        orden.setId(5L);
        orden.setOpticaId(10L);
        orden.setClienteId(3L);
        orden.setEstado(EstadoOrden.LISTO_PARA_ENTREGA);
        when(ordenes.findByIdAndOpticaId(5L, 10L)).thenReturn(Optional.of(orden));

        Optica optica = new Optica();
        optica.setId(10L);
        when(opticas.findById(10L)).thenReturn(Optional.of(optica));
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(anyLong()))
                .thenReturn(List.of());
    }

    @Test
    @DisplayName("Un documento de otra orden no se usa para el ticket")
    void rechazaDocumentoDeOtraOrden() {
        DocumentoTributario ajeno = new DocumentoTributario();
        ajeno.setId(99L);
        ajeno.setOrdenId(77L);
        when(documentos.findByIdAndOpticaId(99L, 10L)).thenReturn(Optional.of(ajeno));

        assertThatThrownBy(() -> servicio.ticket(10L, 5L, 99L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no corresponde a la orden");

        verify(imagenes, never()).generar(any(), any(), any(), any(), any(), any());
    }
}
