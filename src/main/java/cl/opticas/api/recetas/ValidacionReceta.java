package cl.opticas.api.recetas;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.recetas.dto.SolicitudReceta;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Validacion de una prescripcion optica segun la practica chilena.
 *
 * <ul>
 *   <li>Esfera y cilindro aceptan signo (positivo o negativo) y deben ser
 *       multiplos exactos de 0.25 D. En Chile el cilindro suele venir en
 *       negativo, pero se acepta positivo (tecnologos medicos y recetas
 *       extranjeras).</li>
 *   <li>El eje es un entero entre 0 y 180. Depende del cilindro: sin cilindro
 *       no se informa, con cilindro es obligatorio. Los valores 0 y 180 son
 *       equivalentes en optica y ambos se aceptan.</li>
 *   <li>La adicion nunca es negativa y tambien es multiplo de 0.25 D.</li>
 *   <li>DP y altura son medidas milimetricas positivas en pasos de 0.5 mm.
 *       La DP que se registra es la nasopupilar (la mitad de la distancia
 *       total).</li>
 * </ul>
 */
public final class ValidacionReceta {

    public static final BigDecimal PASO_DIOPTRIA = new BigDecimal("0.25");
    public static final BigDecimal PASO_MILIMETRO = new BigDecimal("0.50");

    private static final BigDecimal CERO = BigDecimal.ZERO;
    private static final BigDecimal ESFERA_MAXIMA = new BigDecimal("25.00");
    private static final BigDecimal CILINDRO_MAXIMO = new BigDecimal("15.00");
    private static final BigDecimal ADICION_MAXIMA = new BigDecimal("6.00");
    private static final BigDecimal MEDIDA_MAXIMA = new BigDecimal("99.50");
    private static final int EJE_MAXIMO = 180;

    private ValidacionReceta() {
    }

    /** Lanza {@link ApiException} con el detalle de todas las reglas incumplidas. */
    public static void validar(SolicitudReceta solicitud) {
        if (solicitud == null) {
            return;
        }
        List<String> errores = new ArrayList<>();
        validarOjo("OD", solicitud.odEsfera(), solicitud.odCilindro(), solicitud.odEje(),
                solicitud.odAdicion(), solicitud.odDp(), solicitud.odAltura(), errores);
        validarOjo("OI", solicitud.oiEsfera(), solicitud.oiCilindro(), solicitud.oiEje(),
                solicitud.oiAdicion(), solicitud.oiDp(), solicitud.oiAltura(), errores);

        if (!errores.isEmpty()) {
            throw ApiException.solicitudInvalida(String.join("; ", errores));
        }
    }

    private static void validarOjo(String ojo, BigDecimal esfera, BigDecimal cilindro, Integer eje,
                                   BigDecimal adicion, BigDecimal dp, BigDecimal altura,
                                   List<String> errores) {
        validarDioptriaConSigno(ojo, "la esfera", esfera, ESFERA_MAXIMA, errores);
        validarDioptriaConSigno(ojo, "el cilindro", cilindro, CILINDRO_MAXIMO, errores);
        validarAdicion(ojo, adicion, errores);
        validarEje(ojo, cilindro, eje, errores);
        validarMedida(ojo, "la DP", dp, errores);
        validarMedida(ojo, "la altura", altura, errores);
    }

    private static void validarDioptriaConSigno(String ojo, String campo, BigDecimal valor,
                                                BigDecimal maximo, List<String> errores) {
        if (valor == null) {
            return;
        }
        if (!esMultiplo(valor, PASO_DIOPTRIA)) {
            errores.add(ojo + ": " + campo + " debe ser multiplo de 0.25 (se recibio " + valor + ")");
        }
        if (valor.abs().compareTo(maximo) > 0) {
            errores.add(ojo + ": " + campo + " esta fuera de rango (maximo " + maximo + ")");
        }
    }

    private static void validarAdicion(String ojo, BigDecimal valor, List<String> errores) {
        if (valor == null) {
            return;
        }
        if (valor.signum() < 0) {
            errores.add(ojo + ": la adicion no puede ser negativa");
            return;
        }
        if (!esMultiplo(valor, PASO_DIOPTRIA)) {
            errores.add(ojo + ": la adicion debe ser multiplo de 0.25 (se recibio " + valor + ")");
        }
        if (valor.compareTo(ADICION_MAXIMA) > 0) {
            errores.add(ojo + ": la adicion esta fuera de rango (maximo " + ADICION_MAXIMA + ")");
        }
    }

    private static void validarEje(String ojo, BigDecimal cilindro, Integer eje, List<String> errores) {
        boolean tieneCilindro = cilindro != null && cilindro.signum() != 0;
        if (!tieneCilindro) {
            if (eje != null) {
                errores.add(ojo + ": el eje debe quedar vacio cuando el cilindro es 0");
            }
            return;
        }
        if (eje == null) {
            errores.add(ojo + ": el eje es obligatorio cuando el cilindro tiene valor");
            return;
        }
        if (eje < 0 || eje > EJE_MAXIMO) {
            errores.add(ojo + ": el eje debe ser un entero entre 0 y 180");
        }
    }

    private static void validarMedida(String ojo, String campo, BigDecimal valor, List<String> errores) {
        if (valor == null) {
            return;
        }
        if (valor.signum() <= 0) {
            errores.add(ojo + ": " + campo + " debe ser mayor a 0");
            return;
        }
        if (!esMultiplo(valor, PASO_MILIMETRO)) {
            errores.add(ojo + ": " + campo + " debe ser multiplo de 0.5 mm (se recibio " + valor + ")");
        }
        if (valor.compareTo(MEDIDA_MAXIMA) > 0) {
            errores.add(ojo + ": " + campo + " esta fuera de rango (maximo " + MEDIDA_MAXIMA + " mm)");
        }
    }

    /** Compara con remainder para no depender de la escala del BigDecimal recibido. */
    private static boolean esMultiplo(BigDecimal valor, BigDecimal paso) {
        return valor.remainder(paso).compareTo(CERO) == 0;
    }
}
