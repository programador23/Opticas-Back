package cl.opticas.api.opticas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Actualizacion de los datos de una optica existente. Solo la usa el
 * administrador master.
 */
public record SolicitudActualizacionOptica(
        @NotBlank(message = "El nombre de la optica es obligatorio")
        @Size(max = 150)
        String nombre,

        @NotBlank(message = "El RUT de la empresa es obligatorio")
        String rutEmpresa,

        @NotBlank(message = "La direccion es obligatoria")
        @Size(max = 250)
        String direccion,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        @Size(max = 30)
        String telefono,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB")
        String colorMarca,

        boolean activa
) {
}
