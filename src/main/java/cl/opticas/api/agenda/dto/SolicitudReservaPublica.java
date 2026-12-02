package cl.opticas.api.agenda.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record SolicitudReservaPublica(
        @NotNull Long profesionalId,
        @NotNull LocalDate fecha,
        @NotBlank @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d") String hora,
        @NotBlank @Size(max = 150) String pacienteNombre,
        @Size(max = 20) String pacienteRut,
        @NotBlank @Size(max = 30) String pacienteTelefono) {}
