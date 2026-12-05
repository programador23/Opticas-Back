package cl.opticas.api.agenda;

import cl.opticas.api.clinica.AtencionClinicaRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Eliminar un profesional de la agenda. Si tiene historia (citas o fichas) no
 * se puede borrar sin romper la trazabilidad legal: se desactiva.
 */
class ServicioProfesionalesEliminarTest {

    private static final Long OPTICA = 10L;
    private static final Long PROFESIONAL = 5L;

    private ProfesionalRepositorio profesionales;
    private CitaRepositorio citas;
    private UsuarioRepositorio usuarios;
    private AtencionClinicaRepositorio atenciones;
    private ServicioProfesionales servicio;

    private Profesional profesional;

    @BeforeEach
    void preparar() {
        profesionales = mock(ProfesionalRepositorio.class);
        citas = mock(CitaRepositorio.class);
        usuarios = mock(UsuarioRepositorio.class);
        atenciones = mock(AtencionClinicaRepositorio.class);
        OpticaRepositorio opticas = mock(OpticaRepositorio.class);

        Optica optica = new Optica();
        optica.setId(OPTICA);
        when(opticas.bloquear(OPTICA)).thenReturn(Optional.of(optica));

        servicio = new ServicioProfesionales(profesionales, citas, opticas, usuarios, atenciones);

        profesional = new Profesional();
        profesional.setId(PROFESIONAL);
        profesional.setOpticaId(OPTICA);
        profesional.setNombre("Luis Gonzales");
        profesional.setActivo(true);
        when(profesionales.findByIdAndOpticaId(PROFESIONAL, OPTICA))
                .thenReturn(Optional.of(profesional));
        when(usuarios.findByProfesionalId(PROFESIONAL)).thenReturn(Optional.empty());
    }

    @Test
    void borraElProfesionalCuandoNoTieneHistoria() {
        when(citas.countByProfesionalId(PROFESIONAL)).thenReturn(0L);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(0L);

        var resultado = servicio.eliminar(OPTICA, PROFESIONAL);

        assertTrue(resultado.eliminado());
        verify(profesionales).delete(profesional);
    }

    @Test
    void desactivaEnLugarDeBorrarSiTieneCitas() {
        when(citas.countByProfesionalId(PROFESIONAL)).thenReturn(3L);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(0L);

        var resultado = servicio.eliminar(OPTICA, PROFESIONAL);

        assertFalse(resultado.eliminado());
        assertFalse(profesional.isActivo());
        assertTrue(resultado.mensaje().contains("desactivo"));
        verify(profesionales, never()).delete(any(Profesional.class));
    }

    @Test
    void desactivaEnLugarDeBorrarSiTieneFichas() {
        when(citas.countByProfesionalId(PROFESIONAL)).thenReturn(0L);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(2L);

        var resultado = servicio.eliminar(OPTICA, PROFESIONAL);

        assertFalse(resultado.eliminado());
        assertFalse(profesional.isActivo());
        verify(profesionales, never()).delete(any(Profesional.class));
    }

    /** Al desactivar tambien se borra el horario: un inactivo no necesita bloques. */
    @Test
    void alDesactivarTambienEliminaElHorario() {
        profesional.getHorarios().add(new Horario(profesional, 1,
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(18, 0)));
        profesional.getHorarios().add(new Horario(profesional, 2,
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(18, 0)));
        when(citas.countByProfesionalId(PROFESIONAL)).thenReturn(1L);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(0L);

        servicio.eliminar(OPTICA, PROFESIONAL);

        assertTrue(profesional.getHorarios().isEmpty());
        assertFalse(profesional.isActivo());
    }

    @Test
    void alBorrarTambienEliminaElHorario() {
        profesional.getHorarios().add(new Horario(profesional, 1,
                java.time.LocalTime.of(9, 0), java.time.LocalTime.of(18, 0)));
        when(citas.countByProfesionalId(PROFESIONAL)).thenReturn(0L);
        when(atenciones.countByProfesionalId(PROFESIONAL)).thenReturn(0L);

        servicio.eliminar(OPTICA, PROFESIONAL);

        assertTrue(profesional.getHorarios().isEmpty());
        verify(profesionales).delete(profesional);
    }

    @Test
    void rechazaElBorradoSiTieneUnUsuarioAsociado() {
        Usuario usuario = new Usuario();
        usuario.setId(14L);
        usuario.setEmail("ana@optica.cl");
        when(usuarios.findByProfesionalId(PROFESIONAL)).thenReturn(Optional.of(usuario));

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.eliminar(OPTICA, PROFESIONAL));

        assertEquals(409, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("usuario asociado"));
        verify(profesionales, never()).delete(any(Profesional.class));
    }

    @Test
    void rechazaUnProfesionalDeOtraOptica() {
        when(profesionales.findByIdAndOpticaId(99L, OPTICA)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> servicio.eliminar(OPTICA, 99L));

        assertEquals(404, ex.getEstado().value());
    }
}
