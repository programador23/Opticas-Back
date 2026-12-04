package cl.opticas.api.recetas.dto;

import cl.opticas.api.comun.TipoUso;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos de la prescripcion optica que se registra en el Libro de Recetas. */
public record SolicitudReceta(
        @NotNull(message = "El cliente es obligatorio")
        Long clienteId,

        /** Atencion clinica que respalda la receta. Opcional. */
        Long atencionId,

        @NotNull(message = "La fecha de emision es obligatoria")
        LocalDate fechaEmision,

        LocalDate fechaDespacho,

        @NotBlank(message = "El profesional emisor es obligatorio")
        @Size(max = 150)
        String profesionalNombre,

        /**
         * Profesional que emite la receta. Obligatorio cuando la emite el
         * admin; el tecnologo lo ignora y se usa el de su token.
         */
        Long profesionalId,

        @Size(max = 20)
        String profesionalRut,

        @NotNull(message = "El tipo de uso es obligatorio")
        TipoUso tipoUso,

        BigDecimal odEsfera,
        BigDecimal odCilindro,
        Integer odEje,
        BigDecimal odAdicion,
        BigDecimal odDp,
        BigDecimal odAltura,
        BigDecimal oiEsfera,
        BigDecimal oiCilindro,
        Integer oiEje,
        BigDecimal oiAdicion,
        BigDecimal oiDp,
        BigDecimal oiAltura
) {
}
