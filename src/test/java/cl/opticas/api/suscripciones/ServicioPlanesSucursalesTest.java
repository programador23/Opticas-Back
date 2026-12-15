package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.SolicitudPlan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Sucursales incluidas y precio por sucursal extra en el catalogo de planes. */
class ServicioPlanesSucursalesTest {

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

    private SolicitudPlan solicitud(boolean permanente, Integer maxSucursales,
                                    Long precioExtra) {
        return new SolicitudPlan("PRO", "Pro", null, 79900, 799000, permanente,
                permanente ? 2500000L : null, null, maxSucursales, precioExtra, false, 2, true,
                null, null, null);
    }

    @Test
    void creaPlanConSucursalesIncluidasYPrecioExtra() {
        PlanDto creado = servicio.crear(solicitud(false, 1, 20000L), 1L);

        assertEquals(1, creado.maxSucursales());
        assertEquals(20000L, creado.precioSucursalExtraClp());
    }

    @Test
    void planSinSucursalesDefinidasQuedaIlimitado() {
        PlanDto creado = servicio.crear(solicitud(false, null, null), 1L);

        assertNull(creado.maxSucursales());
        assertNull(creado.precioSucursalExtraClp());
    }

    @Test
    void rechazaPrecioExtraSinSucursalesIncluidas() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(false, null, 20000L), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaPrecioExtraCero() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(false, 1, 0L), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaCeroSucursalesIncluidas() {
        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.crear(solicitud(false, 0, null), 1L));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void planPermanenteIgnoraElPrecioExtra() {
        PlanDto creado = servicio.crear(solicitud(true, 1, 20000L), 1L);

        assertEquals(1, creado.maxSucursales());
        assertNull(creado.precioSucursalExtraClp());
    }

    @Test
    void actualizarRegistraSucursalesYPrecioExtraEnElHistorial() {
        Plan existente = new Plan();
        existente.setId(9L);
        existente.setCodigo("PRO");
        existente.setNombre("Pro");
        existente.setPrecioMensualClp(79900);
        existente.setPrecioAnualClp(799000);
        when(planRepositorio.findById(9L)).thenReturn(Optional.of(existente));

        PlanDto actualizado = servicio.actualizar(9L, solicitud(false, 1, 20000L), 1L);

        assertEquals(1, actualizado.maxSucursales());
        assertEquals(20000L, actualizado.precioSucursalExtraClp());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PlanHistorial>> captor = ArgumentCaptor.forClass(List.class);
        verify(planHistorialRepositorio).saveAll(captor.capture());
        assertTrue(captor.getValue().stream()
                .anyMatch(cambio -> "maxSucursales".equals(cambio.getCampo())
                        && "1".equals(cambio.getValorNuevo())));
        assertTrue(captor.getValue().stream()
                .anyMatch(cambio -> "precioSucursalExtraClp".equals(cambio.getCampo())
                        && "20000".equals(cambio.getValorNuevo())));
    }
}
