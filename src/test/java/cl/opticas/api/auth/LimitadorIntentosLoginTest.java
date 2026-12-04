package cl.opticas.api.auth;

import cl.opticas.api.comun.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LimitadorIntentosLoginTest {

    private LimitadorIntentosLogin limitador(int maximo, long minutos) {
        return new LimitadorIntentosLogin(maximo, maximo, minutos);
    }

    @Test
    void bloqueaTrasElMaximoDeIntentosPorCorreo() {
        LimitadorIntentosLogin limitador = limitador(3, 15);
        String correo = "admin@optica.cl";

        limitador.registrarFallo(correo, "1.1.1.1");
        limitador.registrarFallo(correo, "1.1.1.1");
        limitador.exigirNoBloqueado(correo, "1.1.1.1");

        limitador.registrarFallo(correo, "1.1.1.1");
        ApiException ex = assertThrows(ApiException.class,
                () -> limitador.exigirNoBloqueado(correo, "1.1.1.1"));
        assertEquals(403, ex.getEstado().value());
    }

    @Test
    void bloqueaPorIpAunqueCambieElCorreo() {
        LimitadorIntentosLogin limitador = limitador(2, 15);
        String ip = "2.2.2.2";

        limitador.registrarFallo("uno@optica.cl", ip);
        limitador.registrarFallo("dos@optica.cl", ip);

        ApiException ex = assertThrows(ApiException.class,
                () -> limitador.exigirNoBloqueado("tres@optica.cl", ip));
        assertEquals(403, ex.getEstado().value());
    }

    @Test
    void unLoginExitosoLiberaElContadorDelCorreo() {
        LimitadorIntentosLogin limitador = limitador(2, 15);
        String correo = "admin@optica.cl";

        limitador.registrarFallo(correo, "3.3.3.3");
        limitador.registrarFallo(correo, "3.3.3.3");
        assertThrows(ApiException.class, () -> limitador.exigirNoBloqueado(correo, "3.3.3.3"));

        // El exito libera el correo; la IP se comprueba con otra distinta
        // porque el contador por IP es independiente y sigue bloqueado.
        limitador.registrarExito(correo);
        assertDoesNotThrow(() -> limitador.exigirNoBloqueado(correo, "9.9.9.9"));
    }

    @Test
    void elCorreoNoDistingueMayusculasNiEspacios() {
        LimitadorIntentosLogin limitador = limitador(1, 15);

        limitador.registrarFallo("  Admin@Optica.CL  ", "4.4.4.4");

        assertThrows(ApiException.class,
                () -> limitador.exigirNoBloqueado("admin@optica.cl", "4.4.4.4"));
    }

    @Test
    void laVentanaVencidaLiberaElBloqueo() {
        // Ventana negativa: el registro nace ya expirado, sin depender de la
        // resolucion del reloj.
        LimitadorIntentosLogin limitador = limitador(1, -1);

        limitador.registrarFallo("admin@optica.cl", "5.5.5.5");

        assertDoesNotThrow(() -> limitador.exigirNoBloqueado("admin@optica.cl", "6.6.6.6"));
    }

    @Test
    void noBloqueaConClavesVacias() {
        LimitadorIntentosLogin limitador = limitador(1, 15);

        limitador.registrarFallo(null, null);
        limitador.registrarFallo("", "");

        assertDoesNotThrow(() -> limitador.exigirNoBloqueado(null, null));
    }

    @Test
    void elLimitePorIpEsMasAltoQueElDelCorreo() {
        // 5 por correo, 30 por IP: una oficina con NAT no se bloquea por
        // varios usuarios fallando desde la misma IP.
        LimitadorIntentosLogin limitador = new LimitadorIntentosLogin(5, 30, 15);
        String ip = "7.7.7.7";

        for (int i = 0; i < 10; i++) {
            limitador.registrarFallo("usuario" + i + "@optica.cl", ip);
        }

        // La IP lleva 10 fallos de 30: sigue libre.
        assertDoesNotThrow(() -> limitador.exigirNoBloqueado("nuevo@optica.cl", ip));
    }
}

