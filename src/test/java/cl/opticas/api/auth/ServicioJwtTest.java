package cl.opticas.api.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServicioJwtTest {

    /** 64 caracteres: el minimo que exige HS512. */
    private static final String SECRETO_VALIDO =
            "tZDTnWlqFOA6GHm9dk1LF7b2iyy3aeUMUIu4+MVvrXV4Lvh2xkgdiaNb78e2Y0Dv";

    @Test
    void fallaElArranqueSinSecreto() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new ServicioJwt("", 480));
        assertTrue(ex.getMessage().contains("JWT_SECRET"));
    }

    @Test
    void fallaElArranqueConSecretoNulo() {
        assertThrows(IllegalStateException.class, () -> new ServicioJwt(null, 480));
    }

    @Test
    void fallaElArranqueConSecretoEnBlanco() {
        assertThrows(IllegalStateException.class, () -> new ServicioJwt("   ", 480));
    }

    @Test
    void fallaElArranqueConSecretoCorto() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new ServicioJwt("clave-corta", 480));
        assertTrue(ex.getMessage().contains("demasiado corto"));
    }

    @Test
    void arrancaConUnSecretoDe64Caracteres() {
        assertDoesNotThrow(() -> new ServicioJwt(SECRETO_VALIDO, 480));
    }

    @Test
    void generaYValidaUnToken() {
        ServicioJwt servicio = new ServicioJwt(SECRETO_VALIDO, 480);
        UsuarioPrincipal principal = new UsuarioPrincipal(
                7L, 3L, "Optica Prueba", "#16A34A", null,
                "Ana", "ana@optica.cl", "ADMIN_OPTICA", null);

        String token = servicio.generar(principal);
        UsuarioPrincipal recuperado = servicio.validar(token);

        assertEquals(7L, recuperado.getId());
        assertEquals(3L, recuperado.getOpticaId());
        assertEquals("ADMIN_OPTICA", recuperado.getRol());
        assertEquals("ana@optica.cl", recuperado.getEmail());
    }

    @Test
    void unTokenDeOtraClaveNoEsValido() {
        ServicioJwt emisor = new ServicioJwt(SECRETO_VALIDO, 480);
        ServicioJwt otro = new ServicioJwt(
                "otra-clave-distinta-de-64-caracteres-para-probar-que-no-valida!!", 480);
        UsuarioPrincipal principal = new UsuarioPrincipal(
                1L, null, null, null, null, "Master", "m@optica.cl", "MASTER", null);

        String token = emisor.generar(principal);

        assertThrows(Exception.class, () -> otro.validar(token));
    }
}
