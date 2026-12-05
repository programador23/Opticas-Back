package cl.opticas.api.agenda;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Borrar el horario de un profesional sin eliminarlo. El profesional conserva
 * sus citas y fichas; solo deja de ofrecer horas hasta que se le configure un
 * horario nuevo.
 */
class ServicioProfesionalesHorarioTest {

    private static final Long OPTICA = 10L;
    private static final Long PROFESIONAL = 5L;

    private ProfesionalRepositorio profesionales;
    private ServicioProfesionales servicio;

    private Profesional profesional;

    @BeforeEach
    void preparar() {
        profesionales = mock(ProfesionalRepositorio.class);
        OpticaRepositorio opticas = mock(OpticaRepositorio.class);

        Optica optica = new Optica();
        optica.setId(OPTICA);
        when(opticas.bloquear(OPTICA)).thenReturn(Optional.of(optica));

        servicio = new ServicioProfesionales(profesionales, mock(CitaRepositorio.class), opticas,
                mock(cl.opticas.api.usuarios.UsuarioRepositorio.class),
                mock(cl.opticas.api.clinica.AtencionClinicaRepositorio.class));

        profesional = new Profesional();
        profesional.setId(PROFESIONAL);
        profesional.setOpticaId(OPTICA);
        profesional.setNombre("Luis Gonzales");
        profesional.setActivo(true);
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA))
                .thenReturn(Optional.of(profesional));
    }

    @Test
    void borraLosBloquesDelHorario() {
        profesional.getHorarios().add(new Horario(profesional, 1,
                LocalTime.of(9, 0), LocalTime.of(18, 0)));
        profesional.getHorarios().add(new Horario(profesional, 2,
                LocalTime.of(9, 0), LocalTime.of(18, 0)));

        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        assertTrue(profesional.getHorarios().isEmpty());
        assertTrue(resultado.mensaje().contains("2 bloques"));
    }

    @Test
    void conservaElProfesionalDespuesDeBorrarElHorario() {
        profesional.getHorarios().add(new Horario(profesional, 1,
                LocalTime.of(9, 0), LocalTime.of(18, 0)));

        servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(profesional.isActivo());
        verify(profesionales, never()).delete(any(Profesional.class));
        verify(profesionales).saveAndFlush(profesional);
    }

    @Test
    void avisaCuandoNoHayHorarioConfigurado() {
        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertFalse(resultado.eliminado());
        assertTrue(resultado.mensaje().contains("no tiene horario"));
        verify(profesionales, never()).saveAndFlush(any(Profesional.class));
    }

    @Test
    void rechazaUnProfesionalDeOtraOptica() {
        when(profesionales.findByIdAndOpticaId(99L, OPTICA)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.limpiarHorario(OPTICA, 99L));

        assertEquals(404, ex.getEstado().value());
    }
}
