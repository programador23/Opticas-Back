package cl.opticas.api.sucursales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitudSucursal(
        @NotBlank(message = "El nombre de la sucursal es obligatorio")
        @Size(max = 120)
        String nombre,

        @NotBlank(message = "La direccion es obligatoria")
        @Size(max = 250)
        String direccion,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        @Size(max = 30)
        String telefono
) {
}
