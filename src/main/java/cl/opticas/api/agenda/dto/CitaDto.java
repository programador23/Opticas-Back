package cl.opticas.api.agenda.dto;

import cl.opticas.api.agenda.Cita;
import cl.opticas.api.comun.EstadoCita;

import java.time.LocalDateTime;

public record CitaDto(
        Long id,
        Long clienteId,
        String pacienteNombre,
        String pacienteRut,
        String pacienteTelefono,
        String profesionalNombre,
        String box,
        LocalDateTime inicio,
        LocalDateTime fin,
        EstadoCita estado,
        String notas,
        Long recetaId,
        Long profesionalId
) {
    public static CitaDto de(Cita cita) {
        return new CitaDto(
                cita.getId(),
                cita.getClienteId(),
                cita.getPacienteNombre(),
                cita.getPacienteRut(),
                cita.getPacienteTelefono(),
                cita.getProfesionalNombre(),
                cita.getBox(),
                cita.getInicio(),
                cita.getFin(),
                cita.getEstado(),
                cita.getNotas(),
                cita.getRecetaId(),
                cita.getProfesionalId()
        );
    }
}
