package cl.opticas.api.pagos;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.pagos.dto.PagoDto;
import cl.opticas.api.suscripciones.Ciclo;
import cl.opticas.api.suscripciones.Plan;
import cl.opticas.api.suscripciones.PlanRepositorio;
import cl.opticas.api.suscripciones.Promocion;
import cl.opticas.api.suscripciones.ServicioPromociones;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.suscripciones.Suscripcion;
import cl.opticas.api.suscripciones.SuscripcionRepositorio;
import cl.opticas.api.suscripciones.TipoPromocion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ServicioPagosTest {

    private PagoSuscripcionRepositorio pagoRepositorio;
    private PlanRepositorio planRepositorio;
    private SuscripcionRepositorio suscripcionRepositorio;
    private ServicioPromociones servicioPromociones;
    private ServicioSuscripciones servicioSuscripciones;
    private ConfiguracionMercadoPago configuracion;
    private ClienteMercadoPago cliente;
    private ServicioPagos servicio;

    private Plan plan;

    @BeforeEach
    void preparar() {
        pagoRepositorio = mock(PagoSuscripcionRepositorio.class);
        planRepositorio = mock(PlanRepositorio.class);
        suscripcionRepositorio = mock(SuscripcionRepositorio.class);
        servicioPromociones = mock(ServicioPromociones.class);
        servicioSuscripciones = mock(ServicioSuscripciones.class);
        configuracion = mock(ConfiguracionMercadoPago.class);
        cliente = mock(ClienteMercadoPago.class);
        servicio = new ServicioPagos(pagoRepositorio, planRepositorio, suscripcionRepositorio,
                servicioPromociones, servicioSuscripciones, configuracion, cliente);

        plan = new Plan();
        plan.setId(2L);
        plan.setCodigo("PRO");
        plan.setNombre("Pro");
        plan.setPrecioMensualClp(79900);
        plan.setPrecioAnualClp(799000);
        plan.setActivo(true);

        when(planRepositorio.findByCodigo("PRO")).thenReturn(Optional.of(plan));
        when(planRepositorio.findById(2L)).thenReturn(Optional.of(plan));
        when(pagoRepositorio.findByOpticaIdAndEstado(anyLong(), eq(EstadoPago.PENDIENTE)))
                .thenReturn(Optional.empty());
        when(pagoRepositorio.saveAndFlush(any(PagoSuscripcion.class)))
                .thenAnswer(inv -> {
                    PagoSuscripcion pago = inv.getArgument(0);
                    if (pago.getId() == null) pago.setId(1L);
                    return pago;
                });
        when(pagoRepositorio.save(any(PagoSuscripcion.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(configuracion.urlFrontend()).thenReturn("http://localhost:5173");
    }

    @Test
    void creaCheckoutSimuladoConElPrecioDelPlan() {
        when(configuracion.configurado()).thenReturn(false);
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(null);

        PagoDto pago = servicio.crearCheckout(10L, "PRO", Ciclo.MENSUAL, 13L, "admin@admin.cl");

        assertEquals(79900, pago.montoClp());
        assertEquals(0, pago.descuentoClp());
        assertEquals("PENDIENTE", pago.estado());
        assertTrue(pago.simulado());
        assertEquals("http://localhost:5173/pago?pago=1", pago.urlCheckout());
        verify(cliente, never()).crearPreferencia(any(), anyLong(), any(), any(), any(), any());
    }

    @Test
    void aplicaLaMejorPromocionSobreElPrecioAnual() {
        when(configuracion.configurado()).thenReturn(false);
        Promocion promocion = new Promocion();
        promocion.setId(7L);
        promocion.setTipo(TipoPromocion.PORCENTAJE);
        promocion.setValor(20);
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(promocion);

        PagoDto pago = servicio.crearCheckout(10L, "PRO", Ciclo.ANUAL, 13L, "admin@admin.cl");

        assertEquals(799000, pago.montoClp() + pago.descuentoClp());
        assertEquals(159800, pago.descuentoClp());
        assertEquals(639200, pago.montoClp());
    }

    @Test
    void usaLaOfertaDelPlanAntesQueElPrecioDeLista() {
        when(configuracion.configurado()).thenReturn(false);
        plan.setOfertaMensualClp(59900L);
        plan.setOfertaHasta(LocalDate.now().plusDays(10));
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(null);

        PagoDto pago = servicio.crearCheckout(10L, "PRO", Ciclo.MENSUAL, 13L, "admin@admin.cl");

        assertEquals(59900, pago.montoClp());
    }

    @Test
    void cobraElPrecioUnicoDeUnPlanPermanente() {
        when(configuracion.configurado()).thenReturn(false);
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(null);
        Plan vitalicio = new Plan();
        vitalicio.setId(4L);
        vitalicio.setCodigo("LIFETIME");
        vitalicio.setNombre("Vitalicio");
        vitalicio.setPermanente(true);
        vitalicio.setPrecioPermanenteClp(2500000L);
        vitalicio.setActivo(true);
        when(planRepositorio.findByCodigo("LIFETIME")).thenReturn(Optional.of(vitalicio));

        PagoDto pago = servicio.crearCheckout(10L, "LIFETIME", null, 13L, "admin@admin.cl");

        assertEquals(2500000, pago.montoClp());
        assertEquals("PERMANENTE", pago.ciclo());
        verify(servicioPromociones).mejorPara(4L, 2500000L, LocalDate.now());
    }

    @Test
    void rechazaCobrarUnPlanPermanenteComoMensual() {
        Plan vitalicio = new Plan();
        vitalicio.setId(4L);
        vitalicio.setCodigo("LIFETIME");
        vitalicio.setNombre("Vitalicio");
        vitalicio.setPermanente(true);
        vitalicio.setPrecioPermanenteClp(2500000L);
        vitalicio.setActivo(true);
        when(planRepositorio.findByCodigo("LIFETIME")).thenReturn(Optional.of(vitalicio));

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crearCheckout(10L, "LIFETIME", Ciclo.MENSUAL, 13L, "admin@admin.cl"));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void expiraElCheckoutPendienteAnterior() {
        when(configuracion.configurado()).thenReturn(false);
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(null);
        PagoSuscripcion anterior = new PagoSuscripcion();
        anterior.setId(99L);
        anterior.setEstado(EstadoPago.PENDIENTE);
        when(pagoRepositorio.findByOpticaIdAndEstado(10L, EstadoPago.PENDIENTE))
                .thenReturn(Optional.of(anterior));

        servicio.crearCheckout(10L, "PRO", Ciclo.MENSUAL, 13L, "admin@admin.cl");

        assertEquals(EstadoPago.EXPIRADO, anterior.getEstado());
        verify(pagoRepositorio).saveAndFlush(anterior);
    }

    @Test
    void rechazaUnPlanInactivo() {
        plan.setActivo(false);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crearCheckout(10L, "PRO", Ciclo.MENSUAL, 13L, "admin@admin.cl"));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void noPermiteConfirmarSimuladoConCredencialesReales() {
        when(configuracion.configurado()).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.confirmarSimulado(1L, 10L));

        assertEquals(403, ex.getEstado().value());
    }

    @Test
    void confirmarSimuladoActivaLaSuscripcionConElMontoDelPago() {
        when(configuracion.configurado()).thenReturn(false);
        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setId(5L);
        pago.setOpticaId(10L);
        pago.setPlanId(2L);
        pago.setCiclo(Ciclo.MENSUAL);
        pago.setMontoClp(63920);
        pago.setDescuentoClp(15980);
        pago.setEstado(EstadoPago.PENDIENTE);
        when(pagoRepositorio.findById(5L)).thenReturn(Optional.of(pago));

        Suscripcion suscripcion = new Suscripcion();
        suscripcion.setId(77L);
        when(servicioSuscripciones.activarPagada(10L, 2L, Ciclo.MENSUAL, 63920, 15980, null))
                .thenReturn(suscripcion);

        PagoDto resultado = servicio.confirmarSimulado(5L, 10L);

        assertEquals("APROBADO", resultado.estado());
        assertEquals(77L, resultado.suscripcionId());
        assertNotNull(resultado.pagadoEn());
        verify(servicioSuscripciones).activarPagada(10L, 2L, Ciclo.MENSUAL, 63920, 15980, null);
    }

    @Test
    void noPermiteConfirmarElPagoDeOtraOptica() {
        when(configuracion.configurado()).thenReturn(false);
        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setId(5L);
        pago.setOpticaId(99L);
        pago.setEstado(EstadoPago.PENDIENTE);
        when(pagoRepositorio.findById(5L)).thenReturn(Optional.of(pago));

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.confirmarSimulado(5L, 10L));

        assertEquals(403, ex.getEstado().value());
    }

    @Test
    void noActivaSiElMontoAprobadoNoCoincide() {
        when(configuracion.configurado()).thenReturn(true);
        when(cliente.firmaValida("firma", "req", "ext-1")).thenReturn(true);
        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setId(5L);
        pago.setOpticaId(10L);
        pago.setPlanId(2L);
        pago.setCiclo(Ciclo.MENSUAL);
        pago.setMontoClp(79900);
        pago.setEstado(EstadoPago.PENDIENTE);
        when(pagoRepositorio.findById(5L)).thenReturn(Optional.of(pago));
        when(pagoRepositorio.findByPagoExternoId("ext-1")).thenReturn(Optional.empty());
        // Mercado Pago aprobo solo 1.000 CLP en vez de 79.900.
        when(cliente.consultarPago("ext-1"))
                .thenReturn(new ClienteMercadoPago.PagoExterno("ext-1", "approved", "5", 1000));

        servicio.procesarWebhook("firma", "req", "payment", "ext-1", "ext-1");

        assertEquals(EstadoPago.PENDIENTE, pago.getEstado());
        verify(servicioSuscripciones, never())
                .activarPagada(anyLong(), anyLong(), any(), anyLong(), anyLong(), any());
    }

    @Test
    void activaCuandoElMontoAprobadoCoincide() {
        when(configuracion.configurado()).thenReturn(true);
        when(cliente.firmaValida("firma", "req", "ext-1")).thenReturn(true);
        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setId(5L);
        pago.setOpticaId(10L);
        pago.setPlanId(2L);
        pago.setCiclo(Ciclo.MENSUAL);
        pago.setMontoClp(79900);
        pago.setEstado(EstadoPago.PENDIENTE);
        when(pagoRepositorio.findById(5L)).thenReturn(Optional.of(pago));
        when(pagoRepositorio.findByPagoExternoId("ext-1")).thenReturn(Optional.empty());
        when(cliente.consultarPago("ext-1"))
                .thenReturn(new ClienteMercadoPago.PagoExterno("ext-1", "approved", "5", 79900));
        Suscripcion suscripcion = new Suscripcion();
        suscripcion.setId(88L);
        when(servicioSuscripciones.activarPagada(10L, 2L, Ciclo.MENSUAL, 79900, 0, null))
                .thenReturn(suscripcion);

        servicio.procesarWebhook("firma", "req", "payment", "ext-1", "ext-1");

        assertEquals(EstadoPago.APROBADO, pago.getEstado());
        assertEquals(88L, pago.getSuscripcionId());
    }
}
