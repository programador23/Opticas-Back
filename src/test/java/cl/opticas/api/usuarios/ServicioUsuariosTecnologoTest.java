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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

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
                profesionalRepositorio, encoder);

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
        when(usuarioRepositorio.findByProfesionalId(anyLong())).thenReturn(Optional.empty());
        when(usuarioRepositorio.save(any(Usuario.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void creaUnTecnologoVinculadoASuProfesional() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L));

        assertEquals("TECNOLOGO", creado.rol());
        assertEquals(5L, creado.profesionalId());
        assertEquals("Ana Tecnologa", creado.profesionalNombre());
    }

    @Test
    void exigeProfesionalAlCrearUnTecnologo() {
        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", null)));

        assertEquals(400, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("profesional"));
    }

    @Test
    void rechazaUnProfesionalDeOtraOptica() {
        when(profesionalRepositorio.findByIdAndOpticaId(99L, 10L)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 99L)));

        assertEquals(400, ex.getEstado().value());
    }

    @Test
    void rechazaUnProfesionalInactivo() {
        profesional.setActivo(false);

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L)));

        assertEquals(400, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("inactivo"));
    }

    @Test
    void rechazaUnProfesionalQueYaTieneUsuario() {
        Usuario otro = new Usuario();
        otro.setId(77L);
        otro.setEmail("otro@optica.cl");
        when(usuarioRepositorio.findByProfesionalId(5L)).thenReturn(Optional.of(otro));

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Ana", "ana@optica.cl", "12345678", "TECNOLOGO", 5L)));

        assertEquals(409, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("otro@optica.cl"));
    }

    @Test
    void unVendedorNoLlevaProfesional() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Pedro", "pedro@optica.cl", "12345678", "VENDEDOR", 5L));

        assertNull(creado.profesionalId());
        assertNull(creado.profesionalNombre());
    }

    @Test
    void alCambiarDeTecnologoAVendedorSeLiberaElProfesional() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setProfesionalId(5L);
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));

        UsuarioDto actualizado = servicio.actualizar(20L, 10L,
                new SolicitudActualizacionUsuario("Ana", "ana@optica.cl", "VENDEDOR", null, true));

        assertEquals("VENDEDOR", actualizado.rol());
        assertNull(actualizado.profesionalId());
    }

    @Test
    void elMismoUsuarioPuedeConservarSuProfesionalAlEditarse() {
        Usuario usuario = new Usuario();
        usuario.setId(20L);
        usuario.setOptica(optica);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@optica.cl");
        usuario.setRol("TECNOLOGO");
        usuario.setProfesionalId(5L);
        usuario.setActivo(true);
        when(usuarioRepositorio.findByIdAndOpticaId(20L, 10L)).thenReturn(Optional.of(usuario));
        when(usuarioRepositorio.findByProfesionalId(5L)).thenReturn(Optional.of(usuario));

        UsuarioDto actualizado = servicio.actualizar(20L, 10L,
                new SolicitudActualizacionUsuario("Ana Maria", "ana@optica.cl", "TECNOLOGO", 5L, true));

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
                "Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", 5L));

        assertEquals("ADMIN_OPTICA", creado.rol());
        assertEquals(5L, creado.profesionalId());
        assertEquals("Ana Tecnologa", creado.profesionalNombre());
    }

    @Test
    void unAdminSinProfesionalSoloAdministra() {
        UsuarioDto creado = servicio.crear(10L, new SolicitudUsuario(
                "Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", null));

        assertEquals("ADMIN_OPTICA", creado.rol());
        assertNull(creado.profesionalId());
    }

    @Test
    void unAdminNoPuedeTomarUnProfesionalYaOcupado() {
        Usuario otro = new Usuario();
        otro.setId(77L);
        otro.setEmail("ana@optica.cl");
        when(usuarioRepositorio.findByProfesionalId(5L)).thenReturn(Optional.of(otro));

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(10L,
                new SolicitudUsuario("Paula", "paula@optica.cl", "12345678", "ADMIN_OPTICA", 5L)));

        assertEquals(409, ex.getEstado().value());
    }
}
