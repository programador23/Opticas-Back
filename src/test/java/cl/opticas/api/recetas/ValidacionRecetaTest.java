package cl.opticas.api.recetas;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.TipoUso;
import cl.opticas.api.recetas.dto.SolicitudReceta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidacionRecetaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 26);

    private static SolicitudReceta receta(BigDecimal odEsfera, BigDecimal odCilindro, Integer odEje,
                                          BigDecimal odAdicion, BigDecimal odDp, BigDecimal odAltura,
                                          BigDecimal oiEsfera, BigDecimal oiCilindro, Integer oiEje,
                                          BigDecimal oiAdicion, BigDecimal oiDp, BigDecimal oiAltura) {
        return new SolicitudReceta(1L, null, HOY, null, "Dr. Prueba", null, null, TipoUso.LEJOS,
                odEsfera, odCilindro, odEje, odAdicion, odDp, odAltura,
                oiEsfera, oiCilindro, oiEje, oiAdicion, oiDp, oiAltura);
    }

    private static SolicitudReceta recetaOd(BigDecimal esfera, BigDecimal cilindro, Integer eje,
                                            BigDecimal adicion, BigDecimal dp, BigDecimal altura) {
        return receta(esfera, cilindro, eje, adicion, dp, altura, null, null, null, null, null, null);
    }

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    @DisplayName("Acepta dioptrias en pasos de 0.25 con signo positivo y negativo")
    void aceptaDioptriasValidas() {
        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(d("-1.25"), d("-0.75"), 90, d("2.00"), d("32.0"), d("24.0"))))
                .doesNotThrowAnyException();

        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(d("1.50"), d("0.50"), 180, d("1.75"), d("31.5"), null)))
                .doesNotThrowAnyException();

        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(d("0.00"), d("0.00"), null, null, d("63"), d("30"))))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Rechaza dioptrias que no son multiplo de 0.25")
    void rechazaDioptriasFueraDePaso() {
        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(d("-1.30"), null, null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("esfera")
                .hasMessageContaining("0.25");

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, d("0.10"), 45, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cilindro");
    }

    @Test
    @DisplayName("El eje es obligatorio cuando hay cilindro y debe estar vacio cuando no lo hay")
    void validaDependenciaEjeCilindro() {
        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(d("-1.00"), d("-0.75"), null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("eje es obligatorio");

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(d("-1.00"), d("0.00"), 90, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("eje debe quedar vacio");
    }

    @Test
    @DisplayName("Acepta eje 0 y 180 como equivalentes y rechaza fuera de rango")
    void validaRangoEje() {
        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(null, d("-0.50"), 0, null, null, null)))
                .doesNotThrowAnyException();

        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(null, d("-0.50"), 180, null, null, null)))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, d("-0.50"), 181, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("entre 0 y 180");

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, d("-0.50"), -5, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("entre 0 y 180");
    }

    @Test
    @DisplayName("La adicion nunca es negativa y respeta el paso de 0.25")
    void validaAdicion() {
        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, d("-1.50"), null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("adicion no puede ser negativa");

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, d("2.10"), null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("adicion debe ser multiplo de 0.25");

        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, d("2.25"), null, null)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("DP y altura son milimetros positivos en pasos de 0.5")
    void validaMedidasMilimetricas() {
        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, null, d("32.3"), null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("DP")
                .hasMessageContaining("0.5");

        assertThatThrownBy(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, null, null, d("-2"))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("altura debe ser mayor a 0");

        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, null, d("31.5"), d("24.0"))))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Acumula los errores de ambos ojos en un solo mensaje")
    void acumulaErroresDeAmbosOjos() {
        assertThatThrownBy(() -> ValidacionReceta.validar(
                receta(d("-1.30"), d("-0.75"), null, null, null, null,
                        d("1.10"), null, null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("OD")
                .hasMessageContaining("OI");
    }

    @Test
    @DisplayName("Una receta sin valores opticos es valida: los campos son opcionales")
    void recetaVaciaEsValida() {
        assertThatCode(() -> ValidacionReceta.validar(
                recetaOd(null, null, null, null, null, null)))
                .doesNotThrowAnyException();
    }
}
