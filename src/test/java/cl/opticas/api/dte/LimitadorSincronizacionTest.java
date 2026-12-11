package cl.opticas.api.dte;

import cl.opticas.api.comun.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * El boton de sincronizar consume cuota de SimpleAPI. Sin freno, un usuario
 * apretando el boton agota la cuota y deja sin servicio a todas las opticas.
 */
class LimitadorSincronizacionTest {

    @Test
    @DisplayName("La primera sincronizacion pasa")
    void primeraPasa() {
        var limitador = new LimitadorSincronizacion(60);

        assertThatCode(() -> limitador.registrar(10L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("La segunda inmediata se rechaza con 429")
    void segundaSeRechaza() {
        var limitador = new LimitadorSincronizacion(60);
        limitador.registrar(10L);

        assertThatThrownBy(() -> limitador.registrar(10L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Espere")
                .hasMessageContaining("cuota de SimpleAPI");
    }

    @Test
    @DisplayName("El rechazo es 429, no 400 ni 409")
    void elRechazoEs429() {
        var limitador = new LimitadorSincronizacion(60);
        limitador.registrar(10L);

        assertThatThrownBy(() -> limitador.registrar(10L))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getEstado().value()).isEqualTo(429));
    }

    @Test
    @DisplayName("Cada optica tiene su propio limite")
    void elLimiteEsPorOptica() {
        var limitador = new LimitadorSincronizacion(60);
        limitador.registrar(10L);

        assertThatCode(() -> limitador.registrar(20L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Con espera cero nunca bloquea")
    void esperaCeroNoBloquea() {
        var limitador = new LimitadorSincronizacion(0);
        limitador.registrar(10L);

        assertThatCode(() -> limitador.registrar(10L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Informa cuantos segundos faltan")
    void informaSegundosRestantes() {
        var limitador = new LimitadorSincronizacion(60);
        limitador.registrar(10L);

        // El redondeo hacia arriba puede dar 61 al inicio del intervalo.
        assertThat(limitador.segundosRestantes(10L)).isBetween(1L, 61L);
    }

    @Test
    @DisplayName("Sin sincronizaciones previas no hay espera")
    void sinIntentosNoHayEspera() {
        var limitador = new LimitadorSincronizacion(60);

        assertThat(limitador.segundosRestantes(10L)).isZero();
    }
}
