package cl.opticas.api.clinica;

import cl.opticas.api.auditoria.Auditado;
import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.clinica.dto.AtencionDto;
import cl.opticas.api.clinica.dto.SolicitudAtencion;
import cl.opticas.api.comun.ApiException;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Ficha clinica de la atencion optometrica. El tecnologo solo opera sobre sus
 * propios pacientes; el admin y el master ven toda la optica.
 */
@RestController
@RequestMapping("/api/atenciones")
public class ControladorAtenciones {

    private final ServicioAtenciones servicioAtenciones;
    private final ContextoOptica contextoOptica;

    public ControladorAtenciones(ServicioAtenciones servicioAtenciones,
                                 ContextoOptica contextoOptica) {
        this.servicioAtenciones = servicioAtenciones;
        this.contextoOptica = contextoOptica;
    }

    @PostMapping
    @Auditado(recurso = "atenciones", accion = "CREAR")
    public AtencionDto registrar(@Valid @RequestBody SolicitudAtencion solicitud) {
        contextoOptica.exigirClinico();
        Long opticaId = contextoOptica.opticaId();
        return servicioAtenciones.registrar(opticaId, profesionalDelUsuario(solicitud),
                contextoOptica.usuarioId(), contextoOptica.actual().esTecnologo(),
                contextoOptica.profesionalIdOpcional() != null, solicitud);
    }

    /**
     * Indica si el usuario actual puede crear fichas. El frontend lo usa para
     * ocultar el boton cuando la optica ya tiene un tecnologo.
     */
    @GetMapping("/permiso")
    public PermisoFicha permiso() {
        contextoOptica.exigirClinico();
        return new PermisoFicha(servicioAtenciones.puedeCrearFicha(
                contextoOptica.opticaId(), contextoOptica.actual().esTecnologo(),
                contextoOptica.profesionalIdOpcional() != null));
    }

    public record PermisoFicha(boolean puedeCrear) {
    }

    @GetMapping("/{id}")
    @Auditado(recurso = "atenciones", accion = "LEER")
    public AtencionDto obtener(@PathVariable Long id) {
        contextoOptica.exigirClinico();
        return servicioAtenciones.obtener(id, contextoOptica.opticaId());
    }

    @GetMapping("/cliente/{clienteId}")
    @Auditado(recurso = "atenciones", accion = "LEER")
    public List<AtencionDto> historialCliente(@PathVariable Long clienteId) {
        contextoOptica.exigirClinico();
        return servicioAtenciones.historialCliente(clienteId, contextoOptica.opticaId());
    }

    /**
     * El tecnologo solo ve sus propias atenciones. El admin ve las de toda la
     * optica. El master no entra: no tiene rol clinico.
     */
    @GetMapping("/mias")
    @Auditado(recurso = "atenciones", accion = "LEER")
    public List<AtencionDto> mias(@RequestParam(required = false) String texto) {
        contextoOptica.exigirClinico();
        if (contextoOptica.actual().esTecnologo()) {
            return servicioAtenciones.historialProfesional(contextoOptica.profesionalId(),
                    contextoOptica.opticaId(), texto);
        }
        return servicioAtenciones.historialOptica(contextoOptica.opticaId(), texto);
    }

    /**
     * El tecnologo siempre firma con su propio profesional. El admin usa el
     * suyo si lo tiene (optica atendida por una sola persona); si no, indica
     * cual en el cuerpo. El master no entra: no tiene rol clinico.
     */
    private Long profesionalDelUsuario(SolicitudAtencion solicitud) {
        if (contextoOptica.actual().esTecnologo()) {
            return contextoOptica.profesionalId();
        }
        Long propio = contextoOptica.profesionalIdOpcional();
        if (propio != null) {
            return propio;
        }
        if (solicitud.profesionalId() == null) {
            throw ApiException.solicitudInvalida("Debe indicar el profesional que atiende");
        }
        return solicitud.profesionalId();
    }
}
