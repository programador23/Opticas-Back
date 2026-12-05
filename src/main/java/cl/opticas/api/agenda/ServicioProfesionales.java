package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.ProfesionalDto;
import cl.opticas.api.agenda.dto.SolicitudProfesional;
import cl.opticas.api.clinica.AtencionClinicaRepositorio;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ServicioProfesionales {
    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final ProfesionalRepositorio profesionales;
    private final CitaRepositorio citas;
    private final OpticaRepositorio opticas;
    private final AtencionClinicaRepositorio atenciones;

    public ServicioProfesionales(ProfesionalRepositorio profesionales, CitaRepositorio citas,
                                 OpticaRepositorio opticas, AtencionClinicaRepositorio atenciones) {
        this.profesionales = profesionales;
        this.citas = citas;
        this.opticas = opticas;
        this.atenciones = atenciones;
    }

    // Toda escritura de agenda del tenant adquiere primero este mismo bloqueo.
    Optica bloquear(Long opticaId, boolean publica) {
        Optica optica = opticas.bloquear(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
        if (publica && !optica.isActiva()) throw ApiException.noEncontrado("Optica no encontrada");
        return optica;
    }

    @Transactional(readOnly = true)
    public List<ProfesionalDto> listar(Long opticaId) {
        return profesionales.findByOpticaIdOrderByNombreAsc(opticaId).stream().map(ProfesionalDto::de).toList();
    }

    @Transactional
    public ProfesionalDto guardar(Long opticaId, Long id, SolicitudProfesional solicitud) {
        bloquear(opticaId, false);
        Profesional p = id == null ? new Profesional() : obtener(opticaId, id, false);
        String nombre = solicitud.nombre().trim();
        boolean duplicado = profesionales.findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .anyMatch(otro -> !otro.getId().equals(id) && otro.getNombre().trim().equalsIgnoreCase(nombre));
        if (duplicado) throw ApiException.conflicto("Ya existe un profesional con ese nombre");
        List<SolicitudProfesional.Bloque> ordenados = new ArrayList<>(solicitud.horarios());
        ordenados.sort(Comparator.comparing(SolicitudProfesional.Bloque::diaSemana)
                .thenComparing(SolicitudProfesional.Bloque::inicio));
        SolicitudProfesional.Bloque anterior = null;
        int[] bloquesPorDia = new int[8];
        for (SolicitudProfesional.Bloque bloque : ordenados) {
            if (++bloquesPorDia[bloque.diaSemana()] > 2)
                throw ApiException.solicitudInvalida("Se permiten maximo 2 bloques por dia");
            LocalTime inicio = LocalTime.parse(bloque.inicio(), HORA);
            LocalTime fin = LocalTime.parse(bloque.fin(), HORA);
            if (!fin.isAfter(inicio) || Duration.between(inicio, fin).toMinutes() < solicitud.duracionMinutos())
                throw ApiException.solicitudInvalida("Bloque invalido o menor que la duracion");
            if (anterior != null && anterior.diaSemana().equals(bloque.diaSemana())
                    && bloque.inicio().compareTo(anterior.fin()) < 0)
                throw ApiException.solicitudInvalida("Los bloques no deben solaparse");
            anterior = bloque;
        }
        p.setOpticaId(opticaId);
        p.setNombre(nombre);
        p.setDuracionMinutos(solicitud.duracionMinutos());
        p.setActivo(solicitud.activo());
        p.getHorarios().clear();
        for (SolicitudProfesional.Bloque b : ordenados)
            p.getHorarios().add(new Horario(p, b.diaSemana(), LocalTime.parse(b.inicio(), HORA), LocalTime.parse(b.fin(), HORA)));
        profesionales.saveAndFlush(p);
        // Vincula solo por coincidencia exacta normalizada, sin modificar datos historicos.
        citas.asociarHistoricas(opticaId, p.getId(), nombre);
        return ProfesionalDto.de(p);
    }

    Profesional obtener(Long opticaId, Long id, boolean activo) {
        Profesional p = profesionales.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Profesional no encontrado"));
        if (activo && !p.isActivo()) throw ApiException.noEncontrado("Profesional no encontrado");
        return p;
    }

    /**
     * Borra el profesional completo cuando es seguro: sin fichas clinicas y sin
     * usuario que lo respalde. Las citas se desvinculan (conservan el nombre
     * como texto), asi que la agenda no pierde trazabilidad.
     *
     * <p>Si el profesional tiene fichas clinicas se conserva: la ficha es
     * evidencia legal (Ley 20.584) y no puede quedar sin profesional. En ese
     * caso solo se le quita el horario.
     */
    @Transactional
    public ResultadoEliminacion limpiarHorario(Long opticaId, Long id) {
        bloquear(opticaId, false);
        Profesional p = obtener(opticaId, id, false);
        int bloques = p.getHorarios().size();

        if (atenciones.countByProfesionalId(p.getId()) > 0) {
            if (bloques == 0) {
                return new ResultadoEliminacion(false,
                        "El profesional tiene fichas clinicas y no se puede eliminar. "
                                + "Tampoco tiene horario configurado.");
            }
            p.getHorarios().clear();
            profesionales.saveAndFlush(p);
            return new ResultadoEliminacion(true,
                    "Horario eliminado (" + bloques + (bloques == 1 ? " bloque)." : " bloques).")
                            + " El profesional se conserva porque tiene fichas clinicas.");
        }

        if (p.getUsuarioId() != null) {
            if (bloques == 0) {
                return new ResultadoEliminacion(false,
                        "Este profesional tiene un usuario con acceso al sistema. "
                                + "Para eliminarlo, borre o desvincule ese usuario en Usuarios.");
            }
            p.getHorarios().clear();
            profesionales.saveAndFlush(p);
            return new ResultadoEliminacion(true,
                    "Horario eliminado (" + bloques + (bloques == 1 ? " bloque)." : " bloques).")
                            + " El profesional se conserva porque tiene un usuario con acceso al sistema.");
        }

        // Profesional externo sin historial clinico: se borra completo.
        citas.desvincularProfesional(p.getId());
        profesionales.delete(p);
        profesionales.flush();
        return new ResultadoEliminacion(true,
                "Profesional eliminado" + (bloques == 0 ? "." : " junto con su horario ("
                        + bloques + (bloques == 1 ? " bloque)." : " bloques).")));
    }

    public record ResultadoEliminacion(boolean eliminado, String mensaje) {
    }

    @Transactional(readOnly = true)
    public List<String> disponibilidad(Long opticaId, Long profesionalId, LocalDate fecha, boolean publica) {
        if (publica) opticaActiva(opticaId);
        Profesional p = obtener(opticaId, profesionalId, true);
        validarFecha(fecha);
        if (fecha.isBefore(LocalDate.now(ZONA))) return List.of();
        List<Cita> ocupadas = citas.solapadas(opticaId, p.getId(), p.getNombre(),
                fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay());
        List<String> resultado = new ArrayList<>();
        for (Horario h : p.getHorarios()) {
            if (h.getDiaSemana() != fecha.getDayOfWeek().getValue()) continue;
            LocalDateTime inicio = fecha.atTime(h.getInicio());
            LocalDateTime limite = fecha.atTime(h.getFin());
            while (!inicio.plusMinutes(p.getDuracionMinutos()).isAfter(limite)) {
                LocalDateTime fin = inicio.plusMinutes(p.getDuracionMinutos());
                if (futuroYValido(inicio, fin) && libre(ocupadas, inicio, fin, null))
                    resultado.add(inicio.format(HORA));
                inicio = fin;
            }
        }
        resultado.sort(String::compareTo);
        return resultado;
    }

    void validarTurno(Profesional p, LocalDateTime inicio, LocalDateTime fin, Long excluirId) {
        validarFecha(inicio.toLocalDate());
        validarFecha(fin.toLocalDate());
        if (!futuroYValido(inicio, fin)) throw ApiException.solicitudInvalida("Fecha u hora invalida o pasada");
        if (!inicio.plusMinutes(p.getDuracionMinutos()).equals(fin))
            throw ApiException.solicitudInvalida("La duracion no coincide con la del profesional");
        boolean enBloque = p.getHorarios().stream().anyMatch(h ->
                h.getDiaSemana() == inicio.getDayOfWeek().getValue()
                && inicio.toLocalDate().equals(fin.toLocalDate())
                && !inicio.toLocalTime().isBefore(h.getInicio())
                && !fin.toLocalTime().isAfter(h.getFin())
                && Duration.between(inicio.toLocalDate().atTime(h.getInicio()), inicio).toMinutes()
                    % p.getDuracionMinutos() == 0
                && inicio.getSecond() == 0 && inicio.getNano() == 0);
        if (!enBloque) throw ApiException.solicitudInvalida("Hora fuera de la disponibilidad del profesional");
        if (!libre(citas.solapadas(p.getOpticaId(), p.getId(), p.getNombre(), inicio, fin), inicio, fin, excluirId))
            throw ApiException.conflicto("Horario no disponible");
    }

    void validarFecha(LocalDate fecha) {
        if (fecha.getYear() < 1 || fecha.getYear() > 9998)
            throw ApiException.solicitudInvalida("Fecha invalida");
    }

    private boolean futuroYValido(LocalDateTime inicio, LocalDateTime fin) {
        if (!inicio.isAfter(LocalDateTime.now(ZONA))) return false;
        var reglas = ZONA.getRules();
        if (reglas.getValidOffsets(inicio).isEmpty() || reglas.getValidOffsets(fin).isEmpty()) return false;
        return Duration.between(inicio.atZone(ZONA).toInstant(), fin.atZone(ZONA).toInstant())
                .equals(Duration.between(inicio, fin));
    }

    private boolean libre(List<Cita> ocupadas, LocalDateTime inicio, LocalDateTime fin, Long excluirId) {
        return ocupadas.stream().noneMatch(c -> !c.getId().equals(excluirId)
                && c.getInicio().isBefore(fin) && c.getFin().isAfter(inicio));
    }

    Optica opticaActiva(Long opticaId) {
        return opticas.findById(opticaId).filter(Optica::isActiva)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));
    }

    @Transactional(readOnly = true)
    public ReservaInfo info(Long opticaId) {
        Optica optica = opticaActiva(opticaId);
        return new ReservaInfo(optica.getId(), optica.getNombre(), optica.getColorMarca(),
                optica.tieneLogo() ? optica.getLogoHash() : null,
                profesionales.findByOpticaIdOrderByNombreAsc(opticaId).stream()
                .filter(Profesional::isActivo)
                .map(p -> new ProfesionalPublico(p.getId(), p.getNombre(), p.getDuracionMinutos())).toList());
    }

    public record ProfesionalPublico(Long id, String nombre, int duracionMinutos) {}
    public record ReservaInfo(Long opticaId, String nombre, String colorMarca, String logoHash,
                              List<ProfesionalPublico> profesionales) {}
}
