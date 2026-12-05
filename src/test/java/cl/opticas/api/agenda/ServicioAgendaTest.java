package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.SolicitudCita;
import cl.opticas.api.agenda.dto.SolicitudProfesional;
import cl.opticas.api.agenda.dto.SolicitudReservaPublica;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.EstadoCita;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.recetas.RecetaRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ServicioAgendaTest {
    private final CitaRepositorio citas = mock(CitaRepositorio.class);
    private final ProfesionalRepositorio repositorio = mock(ProfesionalRepositorio.class);
    private final OpticaRepositorio opticas = mock(OpticaRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final RecetaRepositorio recetas = mock(RecetaRepositorio.class);
    private final ServicioProfesionales profesionales = new ServicioProfesionales(repositorio, citas, opticas,
            mock(cl.opticas.api.usuarios.UsuarioRepositorio.class),
            mock(cl.opticas.api.clinica.AtencionClinicaRepositorio.class));
    private final ServicioAgenda agenda = new ServicioAgenda(citas, profesionales, clientes, recetas);
    private final LocalDate fecha = LocalDate.now(ServicioProfesionales.ZONA).plusWeeks(2)
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    private Profesional p;

    @BeforeEach
    void preparar() {
        p = new Profesional();
        ReflectionTestUtils.setField(p, "id", 1L);
        p.setOpticaId(10L);
        p.setNombre("Ana");
        p.setActivo(true);
        p.setDuracionMinutos(30);
        p.getHorarios().add(new Horario(p, 1, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        p.getHorarios().add(new Horario(p, 1, LocalTime.of(11, 0), LocalTime.of(12, 0)));
        when(repositorio.findByIdAndOpticaId(1L, 10L)).thenReturn(Optional.of(p));
        Optica o = new Optica();
        o.setNombre("Optica");
        o.setActiva(true);
        when(opticas.bloquear(10L)).thenReturn(Optional.of(o));
        // Por defecto el RUT no existe y el alta devuelve el mismo objeto con id.
        when(clientes.findByOpticaIdAndRut(anyLong(), anyString())).thenReturn(Optional.empty());
        when(clientes.save(any())).thenAnswer(inv -> {
            Cliente guardado = inv.getArgument(0);
            if (guardado.getId() == null) {
                ReflectionTestUtils.setField(guardado, "id", 99L);
            }
            return guardado;
        });
        when(opticas.findById(10L)).thenReturn(Optional.of(o));
    }

    @Test
    void bloquesYSolapamientoParcial() {
        Cita ocupada = new Cita();
        ocupada.setId(5L);
        ocupada.setInicio(fecha.atTime(9, 15));
        ocupada.setFin(fecha.atTime(9, 45));
        when(citas.solapadas(eq(10L), eq(1L), eq("Ana"), any(), any())).thenReturn(List.of(ocupada));
        assertEquals(List.of("11:00", "11:30"), profesionales.disponibilidad(10L, 1L, fecha, true));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p, fecha.atTime(9, 0), fecha.atTime(9, 30), null));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p, fecha.atTime(10, 0), fecha.atTime(10, 30), null));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p, fecha.atTime(11, 1), fecha.atTime(11, 31), null));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p, fecha.atTime(11, 0), fecha.atTime(11, 45), null));
    }

    @Test
    void reservaPublicaValidaYDevuelveSoloDatosDelTurno() {
        var resultado = agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Paciente", "12.345.678-5", "123456789"));
        assertEquals(fecha.atTime(9, 0), resultado.inicio());
        assertEquals(fecha.atTime(9, 30), resultado.fin());
        assertEquals("Ana", resultado.profesionalNombre());
        verify(opticas).bloquear(10L);
        verify(citas).save(argThat(c -> c.getProfesionalId().equals(1L)
                && c.getEstado() == cl.opticas.api.comun.EstadoCita.AGENDADA
                && c.getPacienteRut().equals("12345678-5")));
        assertEquals(3, ServicioAgenda.ReservaCreada.class.getRecordComponents().length);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void reservaSinRutLoGuardaComoNull(String rut) {
        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Paciente", rut, "123456789"));
        verify(citas).save(argThat(c -> c.getPacienteRut() == null));
    }

    @Test
    void reservaConRutInvalidoSeRechaza() {
        assertThrows(ApiException.class, () -> agenda.reservar(10L,
                new SolicitudReservaPublica(1L, fecha, "09:00", "Paciente", "12345678-9", "123456789")));
        verify(citas, never()).save(any());
    }

    @Test
    void reservaConRutNuevoCreaElPacienteYLoVinculaALaCita() {
        when(clientes.findByOpticaIdAndRut(10L, "12345678-5")).thenReturn(Optional.empty());

        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Paciente Nuevo", "12.345.678-5", "123456789"));

        verify(clientes).save(argThat(c -> c.getRut().equals("12345678-5")
                && c.getNombreCompleto().equals("Paciente Nuevo")
                && c.getNotas() != null && c.getNotas().contains("reserva publica")));
        verify(citas).save(argThat(c -> Long.valueOf(99L).equals(c.getClienteId())));
    }

    @Test
    void reservaConRutExistenteReutilizaElPacienteSinDuplicarlo() {
        Cliente existente = new Cliente();
        ReflectionTestUtils.setField(existente, "id", 42L);
        existente.setOpticaId(10L);
        existente.setRut("12345678-5");
        existente.setNombreCompleto("Paciente Original");
        existente.setTelefonoWhatsapp("56911111111");
        when(clientes.findByOpticaIdAndRut(10L, "12345678-5")).thenReturn(Optional.of(existente));

        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Otro Nombre", "12.345.678-5", "56999999999"));

        verify(clientes, never()).save(any());
        verify(citas).save(argThat(c -> Long.valueOf(42L).equals(c.getClienteId())));
    }

    @Test
    void reservaConRutExistenteSinTelefonoLoCompleta() {
        Cliente existente = new Cliente();
        ReflectionTestUtils.setField(existente, "id", 42L);
        existente.setOpticaId(10L);
        existente.setRut("12345678-5");
        existente.setNombreCompleto("Paciente Original");
        when(clientes.findByOpticaIdAndRut(10L, "12345678-5")).thenReturn(Optional.of(existente));

        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Paciente Original", "12.345.678-5", "56999999999"));

        verify(clientes).save(argThat(c -> "56999999999".equals(c.getTelefonoWhatsapp())));
    }

    @Test
    void reservaSinRutNoCreaPaciente() {
        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00",
                "Paciente", null, "123456789"));

        verify(clientes, never()).save(any());
        verify(citas).save(argThat(c -> c.getClienteId() == null));
    }

    @Test
    void noExponeOtraOpticaNiOpticaInactiva() {
        when(repositorio.findByIdAndOpticaId(1L, 20L)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> profesionales.obtener(20L, 1L, true));
        Optica inactiva = new Optica();
        inactiva.setActiva(false);
        when(opticas.findById(20L)).thenReturn(Optional.of(inactiva));
        when(opticas.bloquear(20L)).thenReturn(Optional.of(inactiva));
        assertThrows(ApiException.class, () -> profesionales.info(20L));
        assertThrows(ApiException.class, () -> agenda.reservar(20L,
                new SolicitudReservaPublica(1L, fecha, "09:00", "P", "12345678-5", "1")));
        verify(citas, never()).save(any());
    }

    @Test
    void internoResuelveNombreEnServidorYValidaReferenciaTenant() {
        var solicitud = new SolicitudCita(999L, "P", null, null, "Falso", null,
                fecha.atTime(9, 0), fecha.atTime(9, 30), null, null, 1L);
        assertThrows(ApiException.class, () -> agenda.crear(10L, solicitud));
        verify(citas, never()).save(any());
        var correcta = new SolicitudCita(null, "P", null, null, "Falso", null,
                fecha.atTime(9, 0), fecha.atTime(9, 30), null, null, 1L);
        when(citas.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertEquals("Ana", agenda.crear(10L, correcta).profesionalNombre());
    }

    @Test
    void rechazaBloquesSolapados() {
        var solicitud = new SolicitudProfesional("Ana", 30, true, List.of(
                new SolicitudProfesional.Bloque(1, "09:00", "10:00"),
                new SolicitudProfesional.Bloque(1, "09:30", "11:00")));
        assertThrows(ApiException.class, () -> profesionales.guardar(10L, null, solicitud));
        verify(repositorio, never()).saveAndFlush(any());
    }

    @Test
    void rechazaMasDeDosBloquesEnUnDia() {
        var solicitud = new SolicitudProfesional("Ana", 30, true, List.of(
                new SolicitudProfesional.Bloque(1, "09:00", "10:00"),
                new SolicitudProfesional.Bloque(1, "11:00", "12:00"),
                new SolicitudProfesional.Bloque(1, "13:00", "14:00")));
        assertThrows(ApiException.class, () -> profesionales.guardar(10L, null, solicitud));
        verify(repositorio, never()).saveAndFlush(any());
    }

    @Test
    void permiteDosBloquesContiguosPorDia() {
        var solicitud = new SolicitudProfesional("Ana", 30, true, List.of(
                new SolicitudProfesional.Bloque(1, "09:00", "10:00"),
                new SolicitudProfesional.Bloque(1, "10:00", "11:00"),
                new SolicitudProfesional.Bloque(2, "09:00", "10:00"),
                new SolicitudProfesional.Bloque(2, "10:00", "11:00")));
        assertEquals(4, profesionales.guardar(10L, null, solicitud).horarios().size());
    }

    @Test
    void pasadoYActualizacionDeLaMismaCita() {
        LocalDateTime inicio = fecha.atTime(9, 0);
        Cita propia = new Cita();
        propia.setId(2L);
        propia.setInicio(inicio);
        propia.setFin(inicio.plusMinutes(30));
        when(citas.solapadas(eq(10L), eq(1L), eq("Ana"), any(), any())).thenReturn(List.of(propia));
        assertDoesNotThrow(() -> profesionales.validarTurno(p, inicio, inicio.plusMinutes(30), 2L));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p, inicio, inicio.plusMinutes(30), null));
        assertThrows(ApiException.class, () -> profesionales.validarTurno(p,
                LocalDate.now(ServicioProfesionales.ZONA).minusDays(1).atTime(9, 0),
                LocalDate.now(ServicioProfesionales.ZONA).minusDays(1).atTime(9, 30), null));
    }

    @Test
    void bloqueaOpticaAntesDeComprobarYGuardar() {
        agenda.reservar(10L, new SolicitudReservaPublica(1L, fecha, "09:00", "P", "12345678-5", "1"));
        var orden = inOrder(opticas, repositorio, citas);
        orden.verify(opticas).bloquear(10L);
        orden.verify(repositorio).findByIdAndOpticaId(1L, 10L);
        orden.verify(citas).solapadas(eq(10L), eq(1L), eq("Ana"), any(), any());
        orden.verify(citas).save(any());
    }

    @Test
    void reactivarCanceladaNoPermiteSolapamiento() {
        Cita cancelada = new Cita();
        cancelada.setId(3L);
        cancelada.setEstado(EstadoCita.CANCELADA);
        cancelada.setProfesionalId(1L);
        cancelada.setInicio(fecha.atTime(9, 0));
        cancelada.setFin(fecha.atTime(9, 30));
        Cita ocupada = new Cita();
        ocupada.setId(4L);
        ocupada.setInicio(fecha.atTime(9, 0));
        ocupada.setFin(fecha.atTime(9, 30));
        when(citas.findByIdAndOpticaId(3L, 10L)).thenReturn(Optional.of(cancelada));
        when(citas.solapadas(eq(10L), eq(1L), eq("Ana"), any(), any())).thenReturn(List.of(ocupada));
        assertThrows(ApiException.class, () -> agenda.cambiarEstado(3L, 10L, EstadoCita.AGENDADA));
        assertEquals(EstadoCita.CANCELADA, cancelada.getEstado());
        verify(citas, never()).save(any());
    }
}
