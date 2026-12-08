package cl.opticas.api.auth;

import cl.opticas.api.agenda.ProfesionalRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.suscripciones.ServicioSuscripciones;
import cl.opticas.api.usuarios.Usuario;
import cl.opticas.api.usuarios.UsuarioRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cambio de contrasena del propio usuario. Es la unica via para el master,
 * que no pertenece a ninguna optica y no puede usar el endpoint de
 * administracion de usuarios.
 */
class ServicioAutenticacionPasswordTest {

    private static final String ACTUAL = "master1234";
    private static final String NUEVA = "ClaveNuevaSegura2026!";

    private UsuarioRepositorio usuarioRepositorio;
    private PasswordEncoder passwordEncoder;
    private ServicioAutenticacion servicio;

    private Usuario master;

    @BeforeEach
    void preparar() {
        usuarioRepositorio = mock(UsuarioRepositorio.class);
        passwordEncoder = mock(PasswordEncoder.class);
        servicio = new ServicioAutenticacion(usuarioRepositorio,
                mock(OpticaRepositorio.class),
                mock(ProfesionalRepositorio.class),
                mock(ServicioSuscripciones.class),
                passwordEncoder,
                mock(ServicioJwt.class),
                mock(ServicioGoogle.class),
                mock(cl.opticas.api.sucursales.SucursalRepositorio.class));

        master = new Usuario();
        master.setId(4L);
        master.setEmail("master@opticas.cl");
        master.setRol("MASTER");
        master.setActivo(true);
        master.setPasswordHash("hash-actual");

        when(usuarioRepositorio.findById(4L)).thenReturn(Optional.of(master));
        when(usuarioRepositorio.save(any(Usuario.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    private UsuarioPrincipal principal() {
        return UsuarioPrincipal.desde(master, null, null);
    }

    @Test
    void cambiaLaContrasenaCuandoLaActualEsCorrecta() {
        when(passwordEncoder.matches(ACTUAL, "hash-actual")).thenReturn(true);
        when(passwordEncoder.matches(NUEVA, "hash-actual")).thenReturn(false);
        when(passwordEncoder.encode(NUEVA)).thenReturn("hash-nuevo");

        servicio.cambiarPasswordPropia(principal(), ACTUAL, NUEVA);

        assertEquals("hash-nuevo", master.getPasswordHash());
        verify(usuarioRepositorio).save(master);
    }

    @Test
    void rechazaCuandoLaContrasenaActualNoCoincide() {
        when(passwordEncoder.matches("incorrecta", "hash-actual")).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.cambiarPasswordPropia(principal(), "incorrecta", NUEVA));

        assertEquals(400, ex.getEstado().value());
        assertTrue(ex.getMessage().contains("actual no es correcta"));
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaRepetirLaMismaContrasena() {
        when(passwordEncoder.matches(ACTUAL, "hash-actual")).thenReturn(true);
        when(passwordEncoder.matches(ACTUAL, "hash-actual")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.cambiarPasswordPropia(principal(), ACTUAL, ACTUAL));

        assertTrue(ex.getMessage().contains("distinta de la actual"));
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaUnaCuentaDeshabilitada() {
        master.setActivo(false);

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.cambiarPasswordPropia(principal(), ACTUAL, NUEVA));

        assertEquals(403, ex.getEstado().value());
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    void rechazaUnUsuarioInexistente() {
        when(usuarioRepositorio.findById(4L)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> servicio.cambiarPasswordPropia(principal(), ACTUAL, NUEVA));

        assertEquals(404, ex.getEstado().value());
    }
}
