package cl.opticas.api.dte;

import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenItem;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.ordenes.Pago;
import cl.opticas.api.ordenes.PagoRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El JSON del DTE tiene que cumplir lo que el SII valida antes de timbrar.
 *
 * <p>El bug que cubre esta prueba: se enviaba el total <b>con IVA</b> como
 * {@code Precio} y como {@code MontoItem}. El SII cuadra la suma de los
 * {@code MontoItem} contra {@code MontoNeto}, asi que el documento se rechazaba
 * por inconsistencia de totales. Ademas faltaba el {@code Acteco}, que es
 * obligatorio para el emisor.
 */
class JsonDteTest {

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

    /** Total de la venta de prueba: $119.000 con IVA, $100.000 neto. */
    private static final long TOTAL = 119000L;

    private Orden orden;
    private DatosTributarios datos;
    private Optica optica;

    @BeforeEach
    void preparar() {
        orden = new Orden();
        orden.setId(5L);
        orden.setOpticaId(10L);
        orden.setNumeroOrden(7L);
        orden.setClienteId(3L);
        orden.setEstado(EstadoOrden.LISTO_PARA_ENTREGA);
        orden.setTotalClp(TOTAL);
        orden.setSubtotalClp(TOTAL);

        // Dos lineas que suman el total, para comprobar el reparto del neto.
        OrdenItem armazon = new OrdenItem();
        armazon.setDescripcion("Armazon");
        armazon.setCantidad(1);
        armazon.setPrecioUnitarioClp(69000);
        OrdenItem cristales = new OrdenItem();
        cristales.setDescripcion("Cristales");
        cristales.setCantidad(1);
        cristales.setPrecioUnitarioClp(50000);
        orden.setItems(List.of(armazon, cristales));

        datos = new DatosTributarios();
        datos.setOpticaId(10L);
        datos.setRazonSocial("Optica Prueba SpA");
        datos.setGiroSii("Venta de lentes");
        datos.setActeco(477300);
        datos.setCodigoSucursal(1);
        datos.setDireccion("Av. Siempre Viva 123");
        datos.setComuna("Santiago");

        optica = new Optica();
        optica.setRutEmpresa("76000000-0");

        Cliente cliente = new Cliente();
        cliente.setRut("12345678-5");
        cliente.setNombreCompleto("Cliente Prueba");

        when(ordenes.bloquearPorIdYOptica(5L, 10L)).thenReturn(Optional.of(orden));
        when(ordenes.findById(5L)).thenReturn(Optional.of(orden));
        when(documentos.findFirstByOrdenIdAndEstadoNotOrderByIdDesc(anyLong(), anyString()))
                .thenReturn(Optional.empty());
        when(clientes.findByIdAndOpticaId(3L, 10L)).thenReturn(Optional.of(cliente));
        when(tributario.datosObligatorios(10L)).thenReturn(datos);
        when(opticas.findById(10L)).thenReturn(Optional.of(optica));
        when(folios.reservarSiguiente(anyLong(), anyInt())).thenReturn(100L);
        when(folios.disponibles(anyLong(), anyInt())).thenReturn(10L);
        when(folios.cafVigente(anyLong(), anyInt())).thenReturn(new byte[]{1});
        when(certificados.archivoDescifrado(10L)).thenReturn(new byte[]{1});
        when(certificados.claveDescifrada(10L)).thenReturn("clave");
        when(clienteApi.generarDte(anyString(), any(), any())).thenReturn("<DTE/>");
        when(clienteApi.generarSobre(anyString(), any(), any())).thenReturn("<EnvioBOLETA/>");
        when(clienteApi.enviarAlSii(any(), anyString(), anyString(), any())).thenReturn("track-1");
        when(documentos.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Pago pago = new Pago();
        pago.setMontoClp(TOTAL);
        pago.setAnulado(false);
        when(pagos.findByOrdenIdAndAnuladoFalseOrderByRegistradoEnAsc(5L))
                .thenReturn(List.of(pago));
    }

    /** JSON que se le mando a SimpleAPI en {@code /dte/generar}. */
    private String jsonEnviado() {
        servicio.emitir(10L, 5L);
        ArgumentCaptor<String> capturado = ArgumentCaptor.forClass(String.class);
        verify(clienteApi).generarDte(capturado.capture(), any(), any());
        return capturado.getValue();
    }

    @Test
    @DisplayName("El detalle va a neto: MontoItem suma MontoNeto, no MontoTotal")
    void detallesEnNeto() {
        String json = jsonEnviado();

        long neto = Math.round(TOTAL / 1.19);
        assertThat(json).contains("\"MontoNeto\":" + neto);
        assertThat(json).contains("\"MontoTotal\":" + TOTAL);
        // Lo que se enviaba antes: el total con IVA como monto del item.
        assertThat(json).doesNotContain("\"MontoItem\":" + TOTAL);

        // Cada linea real de la orden tiene que aparecer.
        assertThat(json).contains("Armazon").contains("Cristales");
    }

    @Test
    @DisplayName("Envia el Acteco y la sucursal del emisor")
    void enviaActecoYSucursal() {
        String json = jsonEnviado();

        assertThat(json).contains("\"Acteco\":477300");
        assertThat(json).contains("\"Sucursal\":1");
    }

    @Test
    @DisplayName("Sin items en la orden igual manda un detalle")
    void detalleMinimoSinItems() {
        orden.setItems(List.of());
        String json = jsonEnviado();

        // Un DTE sin detalle no se puede timbrar: el receptor tiene derecho a
        // saber que compro.
        assertThat(json).contains("\"Detalles\":[{");
        assertThat(json).contains("Servicios opticos");
    }

    @Test
    @DisplayName("La nota de credito usa su propio neto, no el de la boleta")
    void notaCreditoUsaSuNeto() {
        DocumentoTributario boleta = new DocumentoTributario();
        boleta.setId(1L);
        boleta.setOpticaId(10L);
        boleta.setOrdenId(5L);
        boleta.setTipoDte(DocumentoTributario.BOLETA_ELECTRONICA);
        boleta.setFolio(100L);
        boleta.setEstado("ACEPTADO");
        boleta.setNetoClp(100000L);
        boleta.setIvaClp(19000L);
        boleta.setTotalClp(TOTAL);
        boleta.setReceptorRut("12345678-5");
        boleta.setReceptorNombre("Cliente Prueba");
        boleta.setEmitidoEn(java.time.LocalDateTime.now());

        when(documentos.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(boleta));
        when(documentos.findFirstByOpticaIdAndReferenciaTipoDteAndReferenciaFolioAndEstadoNot(
                anyLong(), anyInt(), anyLong(), anyString())).thenReturn(Optional.empty());

        servicio.anular(10L, 1L, "Error en el monto");

        ArgumentCaptor<String> capturado = ArgumentCaptor.forClass(String.class);
        verify(clienteApi).generarDte(capturado.capture(), any(), any());
        String json = capturado.getValue();

        // El bug: la nota reusaba el detalle de la boleta, asi que mandaba los
        // montos de la orden y no los del documento que anula.
        assertThat(json).contains("\"MontoNeto\":100000");
        assertThat(json).contains("Anula boleta folio 100");
        assertThat(json).doesNotContain("Venta de articulos opticos");
    }
}