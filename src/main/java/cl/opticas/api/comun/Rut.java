package cl.opticas.api.comun;

/**
 * Utilidades para el RUT chileno: normalizacion, formateo y validacion
 * del digito verificador mediante Modulo 11.
 */
public final class Rut {

    private Rut() {
    }

    /** Deja el RUT como "12345678-5" (sin puntos, con guion, K mayuscula). */
    public static String normalizar(String rut) {
        if (rut == null) {
            return null;
        }
        String limpio = rut.replaceAll("[.\\s]", "").toUpperCase();
        if (limpio.isEmpty()) {
            return null;
        }
        if (!limpio.contains("-")) {
            if (limpio.length() < 2) {
                return limpio;
            }
            limpio = limpio.substring(0, limpio.length() - 1) + "-" + limpio.charAt(limpio.length() - 1);
        }
        return limpio;
    }

    /** Formatea como "12.345.678-5" para impresion y pantalla. */
    public static String formatear(String rut) {
        String normalizado = normalizar(rut);
        if (normalizado == null || !normalizado.contains("-")) {
            return normalizado;
        }
        String cuerpo = normalizado.substring(0, normalizado.indexOf('-'));
        String dv = normalizado.substring(normalizado.indexOf('-') + 1);
        StringBuilder sb = new StringBuilder();
        int contador = 0;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            sb.append(cuerpo.charAt(i));
            contador++;
            if (contador % 3 == 0 && i > 0) {
                sb.append('.');
            }
        }
        return sb.reverse() + "-" + dv;
    }

    /** Valida formato y digito verificador (Modulo 11). */
    public static boolean esValido(String rut) {
        String normalizado = normalizar(rut);
        if (normalizado == null || !normalizado.matches("\\d{1,8}-[\\dK]")) {
            return false;
        }
        String cuerpo = normalizado.substring(0, normalizado.indexOf('-'));
        char dv = normalizado.charAt(normalizado.length() - 1);
        return dv == calcularDv(cuerpo);
    }

    public static char calcularDv(String cuerpo) {
        int suma = 0;
        int multiplicador = 2;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            suma += Character.getNumericValue(cuerpo.charAt(i)) * multiplicador;
            multiplicador = multiplicador == 7 ? 2 : multiplicador + 1;
        }
        int resto = 11 - (suma % 11);
        if (resto == 11) {
            return '0';
        }
        if (resto == 10) {
            return 'K';
        }
        return Character.forDigit(resto, 10);
    }
}
