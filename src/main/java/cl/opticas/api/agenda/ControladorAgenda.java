package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.CitaDto;
import cl.opticas.api.agenda.dto.SolicitudCita;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.EstadoCita;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/agenda")
public class ControladorAgenda {

    private final ServicioAgenda servicioAgenda;
    private final ContextoOptica contextoOptica;

    public ControladorAgenda(ServicioAgenda servicioAgenda, ContextoOptica contextoOptica) {
        this.servicioAgenda = servicioAgenda;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public List<CitaDto> delDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) String profesional) {
        return servicioAgenda.delDia(contextoOptica.opticaId(), fecha, profesional);
    }

    @GetMapping("/semana")
    public List<CitaDto> deSemana(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) String profesional) {
        return servicioAgenda.deSemana(contextoOptica.opticaId(), desde, profesional);
    }

    @PostMapping
    public CitaDto crear(@Valid @RequestBody SolicitudCita solicitud) {
        return servicioAgenda.crear(contextoOptica.opticaId(), solicitud);
    }

    @PutMapping("/{id}")
    public CitaDto actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudCita solicitud) {
        return servicioAgenda.actualizar(id, contextoOptica.opticaId(), solicitud);
    }

    @PatchMapping("/{id}/estado")
    public CitaDto cambiarEstado(@PathVariable Long id, @RequestBody CambioEstadoCita solicitud) {
        return servicioAgenda.cambiarEstado(id, contextoOptica.opticaId(), solicitud.estado());
    }

    public record CambioEstadoCita(EstadoCita estado) {
    }
}
