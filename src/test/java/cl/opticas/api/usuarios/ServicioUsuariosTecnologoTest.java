package cl.opticas.api.usuarios;

import cl.opticas.api.agenda.Profesional;
import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.usuarios.dto.SolicitudActualizacionUsuario;
import cl.opticas.api.usuarios.dto.SolicitudUsuario;
import cl.opticas.api.usuarios.dto.UsuarioDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * El profesional de agenda nace del usuario que atiende. Un TECNOLOGO siempre
 * atiende; un ADMIN_OPTICA solo cuando la optica es de una sola persona. Los
 * demas roles no llevan profesional.
 */
class ServicioUsuariosTecnologoTest {

    private UsuarioRepositorio usuarioRepositorio;
    private OpticaRepositorio opticaRepositorio;
    private ProfesionalRepositorio profesionalRepositorio;
    private ServicioUsuarios servicio;

    private Optica optica;
    private Profesional profesional;

    @BeforeEach
    void preparar() {
        usuarioRepositorio = mock(UsuarioRepositorio.class);
        opticaRepositorio = mock(OpticaRepositorio.class);
        profesionalRepositorio = mock(ProfesionalRepositorio.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("hash");
        servicio = new ServicioUsuarios(usuarioRepositorio, opticaRepositorio,
                profesionalRepositorio, encoder,
                mock(cl.opticas.api.sucursales.SucursalRepositorio.class));

        optica = new Optica();
        optica.setId(10L);
        optica.setNombre("Optica Pio");
        when(opticaRepositorio.findById(10L)).thenReturn(Optional.of(optica));

        profesional = new Profesional();
        profesional.setId(5L);
        profesional.setOpticaId(10L);
        profesional.setNombre("Ana Tecnologa");
        profesional.setActivo(true);
        when(profesionalRepositorio.findByIdAndOpticaId(5L, 10L))
                .thenReturn(Optional.of(profesional));

        when(usuarioRepositorio.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(usuarioRepositorio.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario guardado = inv.getArgument(0);
            if (guardado.getId() == null) guardado.setId(20L);
            return guardado;
        });
        when(profesionalRepositorio.findByUsuarioId(any())).thenReturn(Optional.empty());
        when(profesionalRepositorio.save(any(Profesional.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void creaUnTecnologoVinculadoASuProfesional() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L, true));

        assertEquals("TECNOLOGO", creado.rol());
        assertEquals(5L, creado.profesionalId());
        assertEquals("Ana Tecnologa", creado.profesionalNombre());
        assertEquals(20L, profesional.getUsuarioId());
    }

    @Test
    void elTecnologoNaceConSuPropioProfesionalSiNoSeIndicaUno() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Ana", "ana@optica.cl", "12345678", "TECNOLOGO", null, true));

        assertEquals("TECNOLOGO", creado.rol());
        assertEquals("Ana", creado.profesionalNombre());
        verify(profesionalRepositorio).save(any(Profesional.class));
    }

    @Test
    void rechazaUnProfesionalDeOtraOptica() {
        when(profesionalRepositorio.findByIdAndOpticaId(99L, 10L)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 99L, true)));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaUnProfesionalInactivo() {
        profesional.setActivo(false);

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L, true)));

        assertEquals(400, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("inactivo"));
    }

    @Test
    void rechazaUnProfesionalQueYaTieneOtroUsuario() {
        profesional.setUsuarioId(77L);

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L, true)));

        assertEquals(409, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("ya tiene un usuario"));
    }

    @Test
    void unVendedorNoLlevaProfesional() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Pedro", "pedro@optica.cl", "12345678", "VENDEDOR", null, false));

        assertNull(creado.profesionalId());
        assertNull(creado.profesionalNombre());
    }

    @Test
    void unVendedorNoPuedeAtenderPacientes() {
        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Pedro", "pedro@optica.cl", "12345678", "VENDEDOR", null, true)));

        assertEquals(400, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("atender pacientes"));
    }

    @Test
    void alCambiarDeTecnologoAVendedorSeLiberaElProfesional() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        profesional.setUsuarioId(20L);
        when(profesionalRepositorio.findByUsuarioId(20L)).thenReturn(Optional.of(profesional));
        when(profesionalRepositorio.contarReferencias(5L)).thenReturn(0L);

        UsuarioDto actualizado = servicio.actualizar(20L, 10L,
                new SolicitudActualizacionUsuario("Ana", "ana@optica.cl", "VENDEDOR", null, false, true));

        assertEquals("VENDEDOR", actualizado.rol());
        assertNull(actualizado.profesionalId());
        // Sin historial el profesional se borra: no queda un recuadro vacio.
        verify(profesionalRepositorio).delete(profesional);
    }

    @Test
    void alCambiarDeTecnologoAVendedorSeConservaElProfesionalConHistorial() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        profesional.setUsuarioId(20L);
        when(profesionalRepositorio.findByUsuarioId(20L)).thenReturn(Optional.of(profesional));
        when(profesionalRepositorio.contarReferencias(5L)).thenReturn(4L);

        servicio.actualizar(20L, 10L,
                new SolicitudActualizacionUsuario("Ana", "ana@optica.cl", "VENDEDOR", null, false, true));

        assertNull(profesional.getUsuarioId());
        verify(profesionalRepositorio, never()).delete(any(Profesional.class));
    }

    @Test
    void elMismoUsuarioPuedeConservarSuProfesionalAlEditarse() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        profesional.setUsuarioId(20L);
        when(profesionalRepositorio.findByUsuarioId(20L)).thenReturn(Optional.of(profesional));

        UsuarioDto actualizado = servicio.actualizar(20L, 10L,
                new SolicitudActualizacionUsuario("Ana Maria", "ana@optica.cl", "TECNOLOGO", 5L, true, true));

        assertEquals("Ana Maria", actualizado.nombre());
        assertEquals(5L, actualizado.profesionalId());
    }

    /**
     * Optica atendida por una sola persona: el dueno administra y atiende. La
     * ficha debe quedar firmada por quien efectuo la prestacion (Decreto
     * 41/2012), asi que el admin tambien puede tener profesional propio.
     */
    @Test
    void unAdminPuedeTenerProfesionalPropio() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", 5L, true));

        assertEquals("ADMIN_OPTICA", creado.rol());
        assertEquals(5L, creado.profesionalId());
        assertEquals("Ana Tecnologa", creado.profesionalNombre());
    }

    @Test
    void unAdminSinProfesionalSoloAdministra() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", null, false));

        assertEquals("ADMIN_OPTICA", creado.rol());
        assertNull(creado.profesionalId());
    }

    @Test
    void unAdminNoPuedeTomarUnProfesionalYaOcupado() {
        profesional.setUsuarioId(77L);

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", 5L, true)));

        assertEquals(409, ex.getEstado().value());
    }

    @Test
    void alEliminarUnUsuarioSinHistorialSeBorraSuProfesional() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        profesional.setUsuarioId(20L);
        when(profesionalRepositorio.findByUsuarioId(20L)).thenReturn(Optional.of(profesional));
        when(profesionalRepositorio.contarReferencias(5L)).thenReturn(0L);

        servicio.eliminar(20L, 10L, 99L);

        verify(profesionalRepositorio).delete(profesional);
        verify(usuarioRepositorio).delete(usuario);
    }

    @Test
    void alEliminarUnUsuarioConHistorialSuProfesionalQuedaExterno() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        profesional.setUsuarioId(20L);
        when(profesionalRepositorio.findByUsuarioId(20L)).thenReturn(Optional.of(profesional));
        when(profesionalRepositorio.contarReferencias(5L)).thenReturn(3L);

        servicio.eliminar(20L, 10L, 99L);

        assertNull(profesional.getUsuarioId());
        verify(profesionalRepositorio, never()).delete(any(Profesional.class));
        verify(usuarioRepositorio).delete(usuario);
    }

    /**
     * La cuenta que creo la optica es el ADMIN_OPTICA mas antiguo. No se puede
     * eliminar: la optica quedaria sin un responsable identificable.
     */
    @Test
    void noSePuedeEliminarAlAdministradorOriginal() {
        Usuario usuario = new Usuario();
        usuario.setId(3L);
        usuario.setOptica(optica);
        usuario.setNombre("Paula");
        usuario.setEmail("paula@optica.cl");
        usuario.setRol("ADMIN_OPTICA");
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(3L, 10L)).thenReturn(Optional.of(usuario));
        when(usuarioRepositorio.administradorOriginal(10L)).thenReturn(3L);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.eliminar(3L, 10L, 99L));

        assertEquals(409, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("no se puede eliminar"));
        verify(usuarioRepositorio, never()).delete(any(Usuario.class));
    }

    @Test
    void elListadoMarcaAlAdministradorOriginal() {
        Usuario original = new Usuario();
        original.setId(3L);
        original.setOptica(optica);
        original.setNombre("Paula");
        original.setEmail("paula@optica.cl");
        original.setRol("ADMIN_OPTICA");
        original.setActivo(true);

        Usuario otro = new Usuario();
        otro.setId(20L);
        otro.setOptica(optica);
        otro.setNombre("Ana");
        otro.setEmail("ana@optica.cl");
        otro.setRol("VENDEDOR");
        otro.setActivo(true);

        when(usuarioRepositorio.findByOpticaIdOrderByNombreAsc(10L))
                .thenReturn(java.util.List.of(original, otro));
        when(usuarioRepositorio.administradorOriginal(10L)).thenReturn(3L);
        when(profesionalRepositorio.findByOpticaIdOrderByNombreAsc(10L))
                .thenReturn(java.util.List.of());

        var lista = servicio.listar(10L);

        assertTrue(lista.get(0).administradorOriginal());
        assertFalse(lista.get(1).administradorOriginal());
    }
}