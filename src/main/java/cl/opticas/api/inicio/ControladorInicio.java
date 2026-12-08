package cl.opticas.api.inicio;

import cl.opticas.api.auth.ContextoOptica;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resumen del dia para la pantalla de inicio. Lo consulta cualquier usuario
 * autenticado de la optica: cada rol ve el mismo tablero, pero el frontend
 * decide que destacar.
 */
@RestController
@RequestMapping("/api/inicio")
public class ControladorInicio {

    private final ServicioInicio servicioInicio;
    private final ContextoOptica contextoOptica;

    public ControladorInicio(ServicioInicio servicioInicio, ContextoOptica contextoOptica) {
        this.servicioInicio = servicioInicio;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public InicioDto resumen() {
        return servicioInicio.resumen(contextoOptica.opticaId(), contextoOptica.sucursalId());
    }
}
