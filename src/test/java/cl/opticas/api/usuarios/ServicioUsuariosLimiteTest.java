package cl.opticas.api.usuarios;

import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.usuarios.dto.SolicitudUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Tope de usuarios activos por optica. El limite lo fija el plan contratado;
 * nulo significa ilimitado.
 */
class ServicioUsuariosLimiteTest {

    private static final Long OPTICA = 10L;

    private UsuarioRepositorio usuarioRepositorio;
    private OpticaRepositorio opticaRepositorio;
    private ServicioUsuarios servicio;
    private Optica optica;

    @BeforeEach
    void preparar() {
        usuarioRepositorio = mock(UsuarioRepositorio.class);
        opticaRepositorio = mock(OpticaRepositorio.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("hash");
        servicio = new ServicioUsuarios(usuarioRepositorio, opticaRepositorio,
                mock(ProfesionalRepositorio.class), encoder,
                mock(cl.opticas.api.sucursales.SucursalRepositorio.class));

        optica = new Optica();
        optica.setId(OPTICA);
        optica.setNombre("Optica Pio");
        when(opticaRepositorio.findById(OPTICA)).thenReturn(Optional.of(optica));
        when(usuarioRepositorio.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(usuarioRepositorio.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void rechazaElAltaCuandoSeAlcanzoElTope() {
        optica.setMaxUsuarios(3);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(3L);

        ApiException ex = assertThrows(ApiException.class, () -> servicio.crear(OPTICA,
                new SolicitudUsuario("Nuevo", "nuevo@optica.cl", "12345678", "VENDEDOR", null, false)));

        assertEquals(409, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("limite de 3 usuarios"));
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    void permiteElAltaCuandoQuedaCupo() {
        optica.setMaxUsuarios(3);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(2L);

        var creado = servicio.crear(OPTICA,
                new SolicitudUsuario("Nuevo", "nuevo@optica.cl", "12345678", "VENDEDOR", null, false));

        assertEquals("Nuevo", creado.nombre());
    }

    @Test
    void sinTopeElAltaEsIlimitada() {
        optica.setMaxUsuarios(null);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(99L);

        var creado = servicio.crear(OPTICA,
                new SolicitudUsuario("Nuevo", "nuevo@optica.cl", "12345678", "VENDEDOR", null, false));

        assertEquals("Nuevo", creado.nombre());
    }

    @Test
    void elLimiteInformaElCupoDisponible() {
        optica.setMaxUsuarios(3);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(2L);

        var limite = servicio.limite(OPTICA);

        assertEquals(2, limite.usados());
        assertEquals(3, limite.maximo());
        assertTrue(limite.puedeAgregar());
    }

    @Test
    void elLimiteMarcaSinCupoAlLlegarAlTope() {
        optica.setMaxUsuarios(3);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(3L);

        var limite = servicio.limite(OPTICA);

        assertFalse(limite.puedeAgregar());
    }

    @Test
    void sinTopeElLimiteSiemprePermiteAgregar() {
        optica.setMaxUsuarios(null);
        when(usuarioRepositorio.countByOpticaIdAndActivoTrue(OPTICA)).thenReturn(50L);

        var limite = servicio.limite(OPTICA);

        assertNull(limite.maximo());
        assertTrue(limite.puedeAgregar());
    }
}
