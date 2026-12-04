package cl.opticas.api.clinica.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Datos de una atencion optometrica. Todos los examenes son opcionales. */
public record SolicitudAtencion(
        @NotNull(message = "El cliente es obligatorio")
        Long clienteId,

        /** Profesional que atiende. El tecnologo lo ignora: usa el de su token. */
        Long profesionalId,

        Long citaId,

        LocalDateTime fechaHora,

        @Size(max = 300)
        String motivoConsulta,

        String antecedentes,

        boolean usaLentes,
        boolean cirugiaRefractiva,
        boolean diabetes,

        @DecimalMin(value = "0.0", message = "La agudeza visual no puede ser negativa")
        @DecimalMax(value = "2.0", message = "La agudeza visual no puede superar 2.0")
        BigDecimal avLejosOdSc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avLejosOiSc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avLejosOdCc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avLejosOiCc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avCercaOdSc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avCercaOiSc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avCercaOdCc,
        @DecimalMin("0.0") @DecimalMax("2.0") BigDecimal avCercaOiCc,

        BigDecimal objOdEsfera,
        BigDecimal objOdCilindro,
        Integer objOdEje,
        BigDecimal objOiEsfera,
        BigDecimal objOiCilindro,
        Integer objOiEje,

        @DecimalMin(value = "0.0", message = "La presion intraocular no puede ser negativa")
        @DecimalMax(value = "80.0", message = "La presion intraocular no puede superar 80")
        BigDecimal pioOd,
        @DecimalMin("0.0") @DecimalMax("80.0") BigDecimal pioOi,

        @Size(max = 10)
        String diagnosticoCie10,

        @Size(max = 300)
        String diagnosticoTexto,

        String plan,

        boolean derivado,

        @Size(max = 300)
        String motivoDerivacion
) {
}
