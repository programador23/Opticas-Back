package cl.opticas.api.suscripciones;

import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * El tope de usuarios de la optica lo fija el plan contratado. Antes de este
 * cambio la optica quedaba con el valor por defecto de V20 (3) aunque pagara
 * un plan con usuarios ilimitados.
 */
class ServicioSuscripcionesCupoTest {

    private PlanRepositorio planRepositorio;
    private SuscripcionRepositorio suscripcionRepositorio;
    private OpticaRepositorio opticaRepositorio;
    private ServicioSuscripciones servicio;

    private Optica optica;

    @BeforeEach
    void preparar() {
        planRepositorio = mock(PlanRepositorio.class);
        suscripcionRepositorio = mock(SuscripcionRepositorio.class);
        opticaRepositorio = mock(OpticaRepositorio.class);
        servicio = new ServicioSuscripciones(planRepositorio, suscripcionRepositorio,
                mock(ServicioPromociones.class), opticaRepositorio);

        optica = new Optica();
        optica.setId(2L);
        optica.setMaxUsuarios(3);

        when(opticaRepositorio.findById(2L)).thenReturn(Optional.of(optica));
        when(suscripcionRepositorio.save(any(Suscripcion.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    private Plan plan(Integer maxUsuarios) {
        Plan plan = new Plan();
        plan.setId(1L);
        plan.setCodigo("PREMIUM");
        plan.setNombre("Premium");
        plan.setMaxUsuarios(maxUsuarios);
        plan.setActivo(true);
        when(planRepositorio.findByCodigo("PREMIUM")).thenReturn(Optional.of(plan));
        when(planRepositorio.findById(1L)).thenReturn(Optional.of(plan));
        return plan;
    }

    @Test
    void activarPagadaAplicaLosUsuariosIlimitadosDelPlan() {
        plan(null);

        servicio.activarPagada(2L, 1L, Ciclo.MENSUAL, 99900, 0, null);

        assertNull(optica.getMaxUsuarios());
        verify(opticaRepositorio).save(optica);
    }

    @Test
    void activarPagadaAplicaElTopeDelPlan() {
        plan(10);

        servicio.activarPagada(2L, 1L, Ciclo.MENSUAL, 99900, 0, null);

        assertEquals(10, optica.getMaxUsuarios());
    }

    @Test
    void iniciarPruebaAplicaElTopeDelPlan() {
        plan(5);

        servicio.iniciarPrueba(2L, "PREMIUM");

        assertEquals(5, optica.getMaxUsuarios());
    }

    @Test
    void iniciarPruebaDejaLaSuscripcionEnPrueba() {
        plan(5);

        Suscripcion creada = servicio.iniciarPrueba(2L, "PREMIUM");

        assertEquals(EstadoSuscripcion.PRUEBA, creada.getEstado());
        assertEquals(LocalDate.now().plusDays(ServicioSuscripciones.DIAS_PRUEBA), creada.getFin());
    }
}
