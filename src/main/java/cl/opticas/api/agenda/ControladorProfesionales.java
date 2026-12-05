package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.ProfesionalDto;
import cl.opticas.api.agenda.dto.SolicitudProfesional;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.opticas.ServicioOpticas;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/agenda")
public class ControladorProfesionales {
    private final ServicioProfesionales servicio;
    private final ContextoOptica contexto;
    private final ServicioOpticas opticas;
    public ControladorProfesionales(ServicioProfesionales servicio, ContextoOptica contexto, ServicioOpticas opticas) {
        this.servicio = servicio;
        this.contexto = contexto;
        this.opticas = opticas;
    }
    @GetMapping("/enlace")
    public ServicioOpticas.EnlaceAgenda enlace() { return opticas.enlace(contexto.opticaId()); }
    @GetMapping("/profesionales")
    public List<ProfesionalDto> listar(@RequestParam(required = false) Long opticaId) {
        // El master gestiona usuarios de cualquier optica sin tener una activa,
        // asi que puede indicar la optica explicitamente.
        if (opticaId != null) {
            contexto.exigirMaster();
            return servicio.listar(opticaId);
        }
        return servicio.listar(contexto.opticaId());
    }
    @PostMapping("/profesionales")
    public ProfesionalDto crear(@Valid @RequestBody SolicitudProfesional solicitud) {
        contexto.exigirAdmin();
        return servicio.guardar(contexto.opticaId(), null, solicitud);
    }
    @PutMapping("/profesionales/{id}")
    public ProfesionalDto actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudProfesional solicitud) {
        // El tecnologo solo puede editar su propio profesional; el admin, cualquiera.
        if (contexto.actual().esTecnologo()) {
            if (!id.equals(contexto.profesionalId())) {
                throw cl.opticas.api.comun.ApiException.prohibido(
                        "Solo puede modificar su propio horario");
            }
            return servicio.guardar(contexto.opticaId(), id, solicitud);
        }
        contexto.exigirAdmin();
        return servicio.guardar(contexto.opticaId(), id, solicitud);
    }

    /**
     * Borra el horario semanal del profesional. El profesional se conserva:
     * mantiene sus citas y fichas, solo deja de ofrecer horas.
     */
    @DeleteMapping("/profesionales/{id}/horario")
    public ServicioProfesionales.ResultadoEliminacion limpiarHorario(@PathVariable Long id) {
        contexto.exigirAdmin();
        return servicio.limpiarHorario(contexto.opticaId(), id);
    }
    @GetMapping("/disponibilidad")
    public List<String> disponibilidad(@RequestParam Long profesionalId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return servicio.disponibilidad(contexto.opticaId(), profesionalId, fecha, false);
    }
}
