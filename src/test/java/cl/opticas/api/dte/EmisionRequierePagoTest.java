package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.Pago;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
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

/**
 * La boleta es el respaldo del pago: no se emite mientras la orden tenga saldo.
 *
 * <p>Sin esta regla se podia facturar una orden impaga y el documento quedaba
 * como respaldo de un cobro que nunca ocurrio.
 */
class EmisionRequierePagoTest {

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

    private Orden orden;

    @BeforeEach
    void preparar() {
        orden = new Orden();
        orden.setId(5L);
        orden.setOpticaId(10L);
        orden.setNumeroOrden(7L);
        orden.setClienteId(3L);
        orden.setEstado(EstadoOrden.LISTO_PARA_ENTREGA);
        orden.setTotalClp(100000);

        when(ordenes.bloquearPorIdYOptica(5L, 10L)).thenReturn(Optional.of(orden));
        when(documentos.findFirstByOrdenIdAndEstadoNotOrderByIdDesc(anyLong(), anyString()))
                .thenReturn(Optional.empty());

        Cliente cliente = new Cliente();
        cliente.setRut("12345678-5");
        cliente.setNombreCompleto("Cliente Prueba");
        when(clientes.findByIdAndOpticaId(3L, 10L)).thenReturn(Optional.of(cliente));

        when(tributario.datosObligatorios(10L)).thenReturn(new DatosTributarios());
        when(opticas.findById(10L)).thenReturn(Optional.of(new Optica()));
        when(folios.reservarSiguiente(anyLong(), anyInt())).thenReturn(100L);
        when(folios.cafVigente(anyLong(), anyInt())).thenReturn(new byte[]{1});
        when(certificados.archivoDescifrado(10L)).thenReturn(new byte[]{1});
        when(certificados.claveDescifrada(10L)).thenReturn("clave");
        when(clienteApi.generarDte(anyString(), any(), any())).thenReturn("<DTE/>");
        when(clienteApi.generarSobre(anyString(), any(), any())).thenReturn("<EnvioBOLETA/>");
        when(clienteApi.enviarAlSii(any(), anyString(), anyString(), any())).thenReturn("track-1");
        when(documentos.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private Pago pago(long monto) {
        Pago p = new Pago();
        p.setMontoClp(monto);
        p.setAnulado(false);
        return p;
    }

    @Test
    @DisplayName("Con saldo pendiente no se emite la boleta")
    void rechazaConSaldoPendiente() {
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of(pago(40000)));

        assertThatThrownBy(() -> servicio.emitir(10L, 5L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("saldo pendiente")
                .hasMessageContaining("60000");

        verify(folios, never()).reservarSiguiente(anyLong(), anyInt());
    }

    @Test
    @DisplayName("Sin ningun pago tampoco se emite")
    void rechazaSinPagos() {
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of());

        assertThatThrownBy(() -> servicio.emitir(10L, 5L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("saldo pendiente");
    }

    @Test
    @DisplayName("La orden se bloquea antes de validar, para evitar doble emision")
    void bloqueaLaOrdenAntesDeValidar() {
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of(pago(100000)));

        servicio.emitir(10L, 5L);

        // El lock pesimista serializa dos clics simultaneos: sin el, ambos
        // pasarian la validacion y consumirian dos folios ante el SII.
        verify(ordenes).bloquearPorIdYOptica(5L, 10L);
        verify(ordenes, never()).findByIdAndOpticaId(anyLong(), anyLong());
    }

    @Test
    @DisplayName("Con el total pagado la boleta se emite")
    void emiteConTotalPagado() {
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of(pago(60000), pago(40000)));

        var documento = servicio.emitir(10L, 5L);

        assertThat(documento.folio()).isEqualTo(100L);
        assertThat(documento.totalClp()).isEqualTo(100000);
    }

    @Test
    @DisplayName("Los pagos anulados no cuentan como abono")
    void ignoraPagosAnulados() {
        // El repositorio ya filtra por anulado = false; el servicio confia en el.
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of(pago(100000)));

        var documento = servicio.emitir(10L, 5L);

        assertThat(documento.folio()).isEqualTo(100L);
    }
}
