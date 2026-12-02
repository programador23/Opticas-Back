package cl.opticas.api.agenda.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record SolicitudProfesional(
        @NotBlank @Size(max = 150) String nombre,
        @NotNull @Min(1) @Max(1440) Integer duracionMinutos,
        @NotNull Boolean activo,
        @NotNull @Size(max = 100) List<@NotNull @Valid Bloque> horarios) {
    public record Bloque(@NotNull @Min(1) @Max(7) Integer diaSemana,
                         @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String inicio,
                         @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String fin) {}
}
