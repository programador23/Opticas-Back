package cl.opticas.api.agenda.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record SolicitudCita(
        Long clienteId,

        @NotBlank(message = "El nombre del paciente es obligatorio")
        @Size(max = 150)
        String pacienteNombre,

        @Size(max = 20) String pacienteRut,
        @Size(max = 30) String pacienteTelefono,

        @Size(max = 150)
        String profesionalNombre,

        @Size(max = 40) String box,

        @NotNull(message = "La hora de inicio es obligatoria")
        LocalDateTime inicio,

        @NotNull(message = "La hora de termino es obligatoria")
        LocalDateTime fin,

        String notas,

        Long recetaId,
        @NotNull(message = "El profesional es obligatorio") Long profesionalId
) {
}
