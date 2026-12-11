package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Una boleta rechazada por el SII no se puede reenviar: el folio ya quedo
 * usado en el CAF. El reintento emite un documento nuevo con el siguiente
 * folio, reutilizando la orden.
 */
class ReintentoEmisionTest {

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

    private DocumentoTributario rechazado;

    private cl.opticas.api.ordenes.Pago pagoDe(long monto) {
        var pago = new cl.opticas.api.ordenes.Pago();
        pago.setMontoClp(monto);
        return pago;
    }

    @BeforeEach
    void preparar() {
        rechazado = new DocumentoTributario();
        rechazado.setId(7L);
        rechazado.setOpticaId(10L);
        rechazado.setOrdenId(20L);
        rechazado.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        rechazado.setFolio(3L);
        rechazado.setEstado("RECHAZADO");
        rechazado.setRespuestaSii("RCT - Rechazado por monto");
        rechazado.setTotalClp(39900L);
        rechazado.setNetoClp(33529L);
        rechazado.setIvaClp(6371L);

        when(documentos.findByIdAndOpticaId(7L, 10L)).thenReturn(Optional.of(rechazado));
    }

    @Test
    @DisplayName("Solo se reintenta una boleta rechazada")
    void soloRechazadas() {
        rechazado.setEstado("ACEPTADO");

        assertThatThrownBy(() -> servicio.reintentar(10L, 7L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Solo se puede reintentar una boleta rechazada");
    }

    @Test
    @DisplayName("No se reintenta una nota de credito")
    void noReintentaNotaDeCredito() {
        rechazado.setTipoDte(DocumentoTributario.NOTA_CREDITO);

        assertThatThrownBy(() -> servicio.reintentar(10L, 7L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Solo se pueden reintentar boletas");
    }

    @Test
    @DisplayName("Un rechazo por configuracion no gasta otro folio")
    void rechazoPorConfiguracionNoReservaFolio() {
        rechazado.setRespuestaSii("EMP - Empresa no autorizada a emitir boletas");

        assertThatThrownBy(() -> servicio.reintentar(10L, 7L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Corrija el problema en Ajustes");

        verify(folios, never()).reservarSiguiente(anyLong(), anyInt());
    }

    @Test
    @DisplayName("Un rechazo por CAF no gasta otro folio")
    void rechazoPorCafNoReservaFolio() {
        rechazado.setRespuestaSii("Error al timbrar: CAF invalido");

        assertThatThrownBy(() -> servicio.reintentar(10L, 7L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Corrija el problema en Ajustes");

        verify(folios, never()).reservarSiguiente(anyLong(), anyInt());
    }

    @Test
    @DisplayName("Un rechazo por monto si se reintenta")
    void rechazoPorMontoReintenta() {
        Orden orden = new Orden();
        orden.setId(20L);
        orden.setNumeroOrden(12L);
        orden.setEstado(EstadoOrden.LISTO_PARA_ENTREGA);
        orden.setTotalClp(39900L);
        orden.setClienteId(5L);
        when(ordenes.bloquearPorIdYOptica(20L, 10L)).thenReturn(Optional.of(orden));

        Cliente cliente = new Cliente();
        cliente.setRut("12345678-5");
        cliente.setNombreCompleto("ANA LOPEZ");
        when(clientes.findByIdAndOpticaId(5L, 10L)).thenReturn(Optional.of(cliente));

        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(20L))
                .thenReturn(List.of(pagoDe(39900L)));
        when(documentos.findFirstByOrdenIdAndEstadoNotOrderByIdDesc(20L, "RECHAZADO"))
                .thenReturn(Optional.empty());

        Optica optica = new Optica();
        optica.setId(10L);
        optica.setRutEmpresa("76543210-3");
        when(opticas.findById(10L)).thenReturn(Optional.of(optica));

        DatosTributarios datos = new DatosTributarios();
        datos.setRazonSocial("Optica Vision Clara SpA");
        datos.setGiroSii("Venta al por menor de articulos opticos");
        datos.setActeco(477300);
        datos.setCodigoSucursal(1);
        datos.setDireccion("Av. Providencia 1234");
        datos.setComuna("Providencia");
        when(tributario.datosObligatorios(10L)).thenReturn(datos);

        when(certificados.archivoDescifrado(10L)).thenReturn(new byte[]{1});
        when(certificados.claveDescifrada(10L)).thenReturn("demo1234");
        when(folios.reservarSiguiente(10L, DocumentoTributario.BOLETA_ELECTRONICA))
                .thenReturn(4L);
        when(folios.cafVigente(10L, DocumentoTributario.BOLETA_ELECTRONICA))
                .thenReturn(new byte[]{2});
        when(clienteApi.generarDte(any(), any(), any())).thenReturn("<DTE/>");
        when(clienteApi.generarSobre(any(), any(), any())).thenReturn("<EnvioBOLETA/>");
        when(clienteApi.enviarAlSii(any(), any(), any(), any())).thenReturn("TRACK-1");
        when(documentos.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resultado = servicio.reintentar(10L, 7L);

        assertThat(resultado.folio()).isEqualTo(4L);
        assertThat(resultado.estado()).isEqualTo("ENVIADO");
        verify(folios).reservarSiguiente(10L, DocumentoTributario.BOLETA_ELECTRONICA);
    }
}
