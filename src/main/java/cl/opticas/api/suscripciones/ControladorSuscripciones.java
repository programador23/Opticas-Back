package cl.opticas.api.suscripciones;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.suscripciones.dto.PlanDto;
import cl.opticas.api.suscripciones.dto.SuscripcionDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ControladorSuscripciones {

    private final ServicioSuscripciones servicioSuscripciones;
    private final ContextoOptica contextoOptica;

    public ControladorSuscripciones(ServicioSuscripciones servicioSuscripciones,
                                    ContextoOptica contextoOptica) {
        this.servicioSuscripciones = servicioSuscripciones;
        this.contextoOptica = contextoOptica;
    }

    /** Catalogo publico de planes, usado por la pagina de registro. */
    @GetMapping("/publico/planes")
    public List<PlanDto> planes() {
        return servicioSuscripciones.planes();
    }

    /** Estado de la suscripcion de la optica activa. */
    @GetMapping("/suscripcion")
    public SuscripcionDto estado() {
        return servicioSuscripciones.estado(contextoOptica.opticaId());
    }

    /** El master activa o renueva el cobro de una optica. */
    @PostMapping("/opticas/{opticaId}/suscripcion")
    public SuscripcionDto activar(@PathVariable Long opticaId,
                                  @Valid @RequestBody SolicitudActivacion solicitud) {
        contextoOptica.exigirMaster();
        return servicioSuscripciones.activar(opticaId, solicitud.planCodigo(),
                solicitud.ciclo() == null ? null : Ciclo.valueOf(solicitud.ciclo()));
    }

    /** Todas las suscripciones, con filtros opcionales. Solo lo usa el master. */
    @GetMapping("/suscripciones")
    public List<SuscripcionDto> listarTodas(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long opticaId) {
        contextoOptica.exigirMaster();
        return servicioSuscripciones.listarTodas(estado, opticaId);
    }

    /** Cancela la suscripcion vigente de una optica. Solo lo usa el master. */
    @PostMapping("/opticas/{opticaId}/suscripcion/cancelar")
    public SuscripcionDto cancelar(@PathVariable Long opticaId) {
        contextoOptica.exigirMaster();
        return servicioSuscripciones.cancelar(opticaId);
    }

    /** Extiende la suscripcion vigente de una optica. Solo lo usa el master. */
    @PostMapping("/opticas/{opticaId}/suscripcion/extender")
    public SuscripcionDto extender(@PathVariable Long opticaId,
                                   @Valid @RequestBody SolicitudExtension solicitud) {
        contextoOptica.exigirMaster();
        return servicioSuscripciones.extender(opticaId, solicitud.dias());
    }

    public record SolicitudExtension(
            @NotNull(message = "Debe indicar los dias a extender")
            @Min(value = 1, message = "Los dias a extender deben ser mayores a cero")
            Integer dias
    ) {
    }

    public record SolicitudActivacion(
            @NotBlank(message = "Debe indicar el plan")
            String planCodigo,
            /**
             * Ciclo de cobro. En planes permanentes puede omitirse: el backend
             * deduce PERMANENTE del plan.
             */
            @Pattern(regexp = "MENSUAL|ANUAL|PERMANENTE",
                    message = "El ciclo debe ser MENSUAL, ANUAL o PERMANENTE")
            String ciclo
    ) {
    }
}
