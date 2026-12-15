package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.SolicitudPlan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Alta y edicion de planes permanentes (pago unico, sin vencimiento). */
class ServicioPlanesPermanenteTest {

    private PlanRepositorio planRepositorio;
    private PlanHistorialRepositorio planHistorialRepositorio;
    private ServicioPlanes servicio;

    @BeforeEach
    void preparar() {
        planRepositorio = mock(PlanRepositorio.class);
        planHistorialRepositorio = mock(PlanHistorialRepositorio.class);
        servicio = new ServicioPlanes(planRepositorio, planHistorialRepositorio,
                mock(SuscripcionRepositorio.class));
        when(planRepositorio.save(any(Plan.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private SolicitudPlan solicitud(boolean permanente, Long precioPermanente,
                                    Long ofertaMensual) {
        return new SolicitudPlan("LIFETIME", "Vitalicio", null, 0, 0, permanente,
                precioPermanente, null, null, null, false, 4, true, ofertaMensual, null, null);
    }

    @Test
    void creaPlanPermanenteConSuPrecioUnico() {
        PlanDto creado = servicio.crear(solicitud(true, 2500000L, null), 1L);

        assertTrue(creado.permanente());
        assertEquals(2500000L, creado.precioPermanenteClp());
        assertEquals(0, creado.precioMensualClp());
        assertEquals(0, creado.precioAnualClp());
    }

    @Test
    void rechazaPlanPermanenteSinPrecio() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(true, null, null), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaPlanPermanenteConPrecioCero() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(true, 0L, null), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaOfertasMensualesEnPlanPermanente() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(true, 2500000L, 1000L), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void planNormalIgnoraElPrecioPermanente() {
        PlanDto creado = servicio.crear(solicitud(false, 2500000L, null), 1L);

        assertFalse(creado.permanente());
        assertNull(creado.precioPermanenteClp());
    }

    @Test
    void actualizarRegistraElCambioAPermanenteEnElHistorial() {
        Plan existente = new Plan();
        existente.setId(9L);
        existente.setCodigo("LIFETIME");
        existente.setNombre("Vitalicio");
        existente.setPrecioMensualClp(49900);
        existente.setPrecioAnualClp(499000);
        when(planRepositorio.findById(9L)).thenReturn(Optional.of(existente));

        PlanDto actualizado = servicio.actualizar(9L, solicitud(true, 2500000L, null), 1L);

        assertTrue(actualizado.permanente());
        assertEquals(2500000L, actualizado.precioPermanenteClp());
        org.mockito.ArgumentCaptor<java.util.List<PlanHistorial>> captor =
                org.mockito.ArgumentCaptor.forClass(java.util.List.class);
        org.mockito.Mockito.verify(planHistorialRepositorio).saveAll(captor.capture());
        assertTrue(captor.getValue().stream()
                .anyMatch(cambio -> "permanente".equals(cambio.getCampo())
                        && "false".equals(cambio.getValorAnterior())
                        && "true".equals(cambio.getValorNuevo())));
    }
}
