package cl.opticas.api.agenda.dto;

import cl.opticas.api.agenda.Profesional;
import java.time.format.DateTimeFormatter;
import java.util.List;

public record ProfesionalDto(Long id, String nombre, int duracionMinutos, boolean activo,
                             Long usuarioId, List<Bloque> horarios) {
    public record Bloque(int diaSemana, String inicio, String fin) {}
    public static ProfesionalDto de(Profesional p) {
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("HH:mm");
        return new ProfesionalDto(p.getId(), p.getNombre(), p.getDuracionMinutos(), p.isActivo(),
                p.getUsuarioId(),
                p.getHorarios().stream().map(h -> new Bloque(h.getDiaSemana(),
                        h.getInicio().format(formato), h.getFin().format(formato))).toList());
    }
}
