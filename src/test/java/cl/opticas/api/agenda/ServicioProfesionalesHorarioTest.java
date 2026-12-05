package cl.opticas.api.agenda;

import cl.opticas.api.clinica.AtencionClinicaRepositorio;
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
 * Borrar un profesional desde "Profesionales y horarios". Se borra completo
 * cuando es seguro; si tiene fichas clinicas o un usuario asociado se conserva
 * y solo se le quita el horario.
 */
class ServicioProfesionalesHorarioTest {

    private static final Long OPTICA = 10L;
    private static final Long PROFESIONAL = 5L;

    private ProfesionalRepositorio profesionales;
    private CitaRepositorio citas;
    private AtencionClinicaRepositorio atenciones;
    private ServicioProfesionales servicio;

    private Profesional profesional;

    @BeforeEach
    void preparar() {
        profesionales = mock(ProfesionalRepositorio.class);
        citas = mock(CitaRepositorio.class);
        atenciones = mock(AtencionClinicaRepositorio.class);
        OpticaRepositorio opticas = mock(OpticaRepositorio.class);

        Optica optica = new Optica();
        optica.setId(OPTICA);
        when(opticas.bloquear(OPTICA)).thenReturn(Optional.of(optica));

        servicio = new ServicioProfesionales(profesionales, citas, opticas, atenciones);

        profesional = new Profesional();
        profesional.setId(PROFESIONAL);
        profesional.setOpticaId(OPTICA);
        profesional.setNombre("Luis Gonzales");
        profesional.setActivo(true);
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA))
                .thenReturn(Optional.of(profesional));
    }

    private void conHorario(int bloques) {
        for (int dia = 1; dia <= bloques; dia++) {
            profesional.getHorarios().add(new Horario(profesional, dia,
                    LocalTime.of(9, 0), LocalTime.of(18, 0)));
        }
    }

    @Test
    void borraElProfesionalExternoCompleto() {
        conHorario(2);

        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        assertTrue(resultado.mensaje().contains("Profesional eliminado"));
        verify(profesionales).delete(profesional);
        verify(citas).desvincularProfesional(PROFESIONAL);
    }

    @Test
    void borraElProfesionalExternoAunqueNoTengaHorario() {
        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        verify(profesionales).delete(profesional);
    }

    @Test
    void conservaElProfesionalConFichasClinicasYSoloBorraElHorario() {
        conHorario(2);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(3L);

        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        assertTrue(resultado.mensaje().contains("fichas clinicas"));
        assertTrue(profesional.getHorarios().isEmpty());
        verify(profesionales, never()).delete(any(Profesional.class));
        verify(profesionales).saveAndFlush(profesional);
    }

    @Test
    void conservaElProfesionalConUsuarioAsociadoYSoloBorraElHorario() {
        conHorario(1);
        profesional.setUsuarioId(14L);

        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        assertTrue(resultado.mensaje().contains("usuario con acceso al sistema"));
        assertTrue(profesional.getHorarios().isEmpty());
        verify(profesionales, never()).delete(any(Profesional.class));
    }

    @Test
    void avisaCuandoNoHayNadaQueBorrar() {
        profesional.setUsuarioId(14L);

        var resultado = servicio.limpiarHorario(OPTICA, PROFESIONAL);

        assertFalse(resultado.eliminado());
        assertTrue(resultado.mensaje().contains("borre o desvincule"));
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