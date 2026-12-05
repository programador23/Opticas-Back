package cl.opticas.api.clinica;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * Firma electronica simple de la ficha clinica (Ley 19.799).
 *
 * El hash se calcula sobre una representacion canonica del contenido clinico:
 * los campos se ordenan siempre igual y los nulos se representan como cadena
 * vacia, de modo que el mismo contenido produce siempre el mismo hash. Si
 * alguien altera un valor en la base, el hash deja de coincidir.
 */
@Component
public class FirmaFicha {

    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /**
     * Calcula el SHA-256 del contenido clinico de la atencion. No incluye el
     * id ni los timestamps de creacion, que la base asigna despues.
     */
    public String calcular(AtencionClinica atencion) {
        StringBuilder canonico = new StringBuilder();
        agregar(canonico, "opticaId", atencion.getOpticaId());
        agregar(canonico, "clienteId", atencion.getClienteId());
        agregar(canonico, "profesionalId", atencion.getProfesionalId());
        agregar(canonico, "fechaHora", fecha(atencion.getFechaHora()));
        agregar(canonico, "motivoConsulta", atencion.getMotivoConsulta());
        agregar(canonico, "antecedentes", atencion.getAntecedentes());
        agregar(canonico, "usaLentes", atencion.isUsaLentes());
        agregar(canonico, "cirugiaRefractiva", atencion.isCirugiaRefractiva());
        agregar(canonico, "diabetes", atencion.isDiabetes());
        agregar(canonico, "avLejosOdSc", atencion.getAvLejosOdSc());
        agregar(canonico, "avLejosOiSc", atencion.getAvLejosOiSc());
        agregar(canonico, "avLejosOdCc", atencion.getAvLejosOdCc());
        agregar(canonico, "avLejosOiCc", atencion.getAvLejosOiCc());
        agregar(canonico, "avCercaOdSc", atencion.getAvCercaOdSc());
        agregar(canonico, "avCercaOiSc", atencion.getAvCercaOiSc());
        agregar(canonico, "avCercaOdCc", atencion.getAvCercaOdCc());
        agregar(canonico, "avCercaOiCc", atencion.getAvCercaOiCc());
        agregar(canonico, "objOdEsfera", atencion.getObjOdEsfera());
        agregar(canonico, "objOdCilindro", atencion.getObjOdCilindro());
        agregar(canonico, "objOdEje", atencion.getObjOdEje());
        agregar(canonico, "objOiEsfera", atencion.getObjOiEsfera());
        agregar(canonico, "objOiCilindro", atencion.getObjOiCilindro());
        agregar(canonico, "objOiEje", atencion.getObjOiEje());
        agregar(canonico, "pioOd", atencion.getPioOd());
        agregar(canonico, "pioOi", atencion.getPioOi());
        agregar(canonico, "diagnosticoCie10", atencion.getDiagnosticoCie10());
        agregar(canonico, "diagnosticoTexto", atencion.getDiagnosticoTexto());
        agregar(canonico, "plan", atencion.getPlan());
        agregar(canonico, "derivado", atencion.isDerivado());
        agregar(canonico, "motivoDerivacion", atencion.getMotivoDerivacion());
        return sha256(canonico.toString());
    }

    /** Verifica que el contenido actual siga coincidiendo con el hash firmado. */
    public boolean verificar(AtencionClinica atencion) {
        if (atencion.getHashSha256() == null) {
            return false;
        }
        return MessageDigest.isEqual(
                atencion.getHashSha256().getBytes(StandardCharsets.UTF_8),
                calcular(atencion).getBytes(StandardCharsets.UTF_8));
    }

    private void agregar(StringBuilder destino, String campo, Object valor) {
        destino.append(campo).append('=');
        if (valor == null) {
            destino.append("");
        } else if (valor instanceof Boolean booleano) {
            destino.append(booleano ? "true" : "false");
        } else {
            destino.append(valor);
        }
        destino.append('\n');
    }

    private String fecha(LocalDateTime valor) {
        return valor == null ? null : valor.format(FORMATO);
    }

    private String sha256(String contenido) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(contenido.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
