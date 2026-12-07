package cl.opticas.api.dte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo de anulacion de una boleta. Queda registrado en el SII. */
public record SolicitudAnulacion(
        @NotBlank(message = "Debe registrar el motivo de la anulacion")
        @Size(max = 200, message = "El motivo no puede superar los 200 caracteres")
        String motivo
) {
}
