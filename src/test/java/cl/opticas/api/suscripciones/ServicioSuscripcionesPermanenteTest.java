package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.suscripciones.dto.SuscripcionDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Venta y vigencia de planes permanentes: pago unico, sin vencimiento. */
class ServicioSuscripcionesPermanenteTest {

    private PlanRepositorio planRepositorio;
    private SuscripcionRepositorio suscripcionRepositorio;
    private ServicioPromociones servicioPromociones;
    private OpticaRepositorio opticaRepositorio;
    private ServicioSuscripciones servicio;

    private Plan permanente;
    private Plan normal;

    @BeforeEach
    void preparar() {
        planRepositorio = mock(PlanRepositorio.class);
        suscripcionRepositorio = mock(SuscripcionRepositorio.class);
        servicioPromociones = mock(ServicioPromociones.class);
        opticaRepositorio = mock(OpticaRepositorio.class);
        servicio = new ServicioSuscripciones(planRepositorio, suscripcionRepositorio,
                servicioPromociones, opticaRepositorio);

        permanente = new Plan();
        permanente.setId(4L);
        permanente.setCodigo("LIFETIME");
        permanente.setNombre("Vitalicio");
        permanente.setPermanente(true);
        permanente.setPrecioPermanenteClp(2500000L);
        permanente.setActivo(true);

        normal = new Plan();
        normal.setId(2L);
        normal.setCodigo("PRO");
        normal.setNombre("Pro");
        normal.setPrecioMensualClp(79900);
        normal.setPrecioAnualClp(799000);
        normal.setActivo(true);

        when(planRepositorio.findByCodigo("LIFETIME")).thenReturn(Optional.of(permanente));
        when(planRepositorio.findByCodigo("PRO")).thenReturn(Optional.of(normal));
        when(planRepositorio.findById(4L)).thenReturn(Optional.of(permanente));
        when(planRepositorio.findById(2L)).thenReturn(Optional.of(normal));
        when(suscripcionRepositorio.findByOpticaIdAndEstadoIn(anyLong(), anyList()))
                .thenReturn(Optional.empty());
        when(suscripcionRepositorio.save(any(Suscripcion.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(opticaRepositorio.findById(anyLong())).thenReturn(Optional.of(new Optica()));
        when(servicioPromociones.mejorPara(anyLong(), anyLong(), any(LocalDate.class)))
                .thenReturn(null);
    }

    @Test
    void activarPlanPermanenteCobraElPrecioUnicoYSinVencimiento() {
        SuscripcionDto dto = servicio.activar(2L, "LIFETIME", null);

        assertEquals("PERMANENTE", dto.ciclo());
        assertEquals(2500000L, dto.montoClp());
        assertNull(dto.fin());
        assertNull(dto.diasRestantes());
        assertTrue(dto.vigente());
        assertEquals("ACTIVA", dto.estado());
    }

    @Test
    void activarPlanPermanenteAceptaElCicloPermanente() {
        SuscripcionDto dto = servicio.activar(2L, "LIFETIME", Ciclo.PERMANENTE);

        assertEquals("PERMANENTE", dto.ciclo());
    }

    @Test
    void noVendePlanPermanenteComoMensual() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.activar(2L, "LIFETIME", Ciclo.MENSUAL));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void noVendePlanNormalComoPermanente() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.activar(2L, "PRO", Ciclo.PERMANENTE));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void suscripcionPermanenteSigueVigenteEnCualquierFecha() {
        SuscripcionDto dto = servicio.activar(2L, "LIFETIME", null);
        Suscripcion entidad = new Suscripcion();
        entidad.setCiclo(Ciclo.PERMANENTE);
        entidad.setEstado(EstadoSuscripcion.ACTIVA);
        entidad.setInicio(LocalDate.now());
        entidad.setFin(null);

        assertTrue(entidad.vigente(LocalDate.now().plusYears(50)));
        assertTrue(dto.vigente());
    }

    @Test
    void activarPagadaDePlanPermanenteQuedaSinFin() {
        Suscripcion creada = servicio.activarPagada(2L, 4L, Ciclo.PERMANENTE, 2500000, 0, null);

        assertEquals(Ciclo.PERMANENTE, creada.getCiclo());
        assertNull(creada.getFin());
        assertEquals(EstadoSuscripcion.ACTIVA, creada.getEstado());
    }

    @Test
    void noExtiendeUnaSuscripcionPermanente() {
        Suscripcion entidad = new Suscripcion();
        entidad.setCiclo(Ciclo.PERMANENTE);
        entidad.setEstado(EstadoSuscripcion.ACTIVA);
        entidad.setInicio(LocalDate.now());
        when(suscripcionRepositorio.findByOpticaIdAndEstadoIn(anyLong(), anyList()))
                .thenReturn(Optional.of(entidad));

        ApiException ex = assertThrows(ApiException.class, () -> servicio.extender(2L, 10));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void planNormalSigueCobrandoMensual() {
        SuscripcionDto dto = servicio.activar(2L, "PRO", Ciclo.MENSUAL);

        assertEquals("MENSUAL", dto.ciclo());
        assertEquals(79900L, dto.montoClp());
        assertEquals(LocalDate.now().plusMonths(1), dto.fin());
        assertFalse(dto.fin() == null);
    }
}
