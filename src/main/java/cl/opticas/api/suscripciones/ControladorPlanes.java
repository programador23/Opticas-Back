package cl.opticas.api.suscripciones;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.PlanHistorialDto;
import cl.opticas.api.suscripciones.dto.SolicitudPlan;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administracion del catalogo de planes. Exclusivo del administrador master. */
@RestController
@RequestMapping("/api/planes")
public class ControladorPlanes {

    private final ServicioPlanes servicioPlanes;
    private final ContextoOptica contextoOptica;

    public ControladorPlanes(ServicioPlanes servicioPlanes, ContextoOptica contextoOptica) {
        this.servicioPlanes = servicioPlanes;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public List<PlanDto> listar() {
        contextoOptica.exigirMaster();
        return servicioPlanes.listar();
    }

    @PostMapping
    public PlanDto crear(@Valid @RequestBody SolicitudPlan solicitud) {
        contextoOptica.exigirMaster();
        return servicioPlanes.crear(solicitud, contextoOptica.usuarioId());
    }

    @PutMapping("/{id}")
    public PlanDto actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudPlan solicitud) {
        contextoOptica.exigirMaster();
        return servicioPlanes.actualizar(id, solicitud, contextoOptica.usuarioId());
    }

    /** Desactiva el plan. No se borra: las suscripciones historicas lo referencian. */
    @DeleteMapping("/{id}")
    public PlanDto desactivar(@PathVariable Long id) {
        contextoOptica.exigirMaster();
        return servicioPlanes.desactivar(id, contextoOptica.usuarioId());
    }

    @GetMapping("/{id}/historial")
    public List<PlanHistorialDto> historial(@PathVariable Long id) {
        contextoOptica.exigirMaster();
        return servicioPlanes.historial(id);
    }
}
