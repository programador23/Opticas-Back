package cl.opticas.api.opticas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.opticas.dto.OpticaDto;
import cl.opticas.api.opticas.dto.SolicitudOptica;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administracion de opticas (tenants). Exclusivo del administrador master. */
@RestController
@RequestMapping("/api/opticas")
public class ControladorOpticas {

    private final ServicioOpticas servicioOpticas;
    private final ContextoOptica contextoOptica;

    public ControladorOpticas(ServicioOpticas servicioOpticas, ContextoOptica contextoOptica) {
        this.servicioOpticas = servicioOpticas;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public List<OpticaDto> listar() {
        contextoOptica.exigirMaster();
        return servicioOpticas.listar();
    }

    @PostMapping
    public OpticaDto crear(@Valid @RequestBody SolicitudOptica solicitud) {
        contextoOptica.exigirMaster();
        return servicioOpticas.crear(solicitud);
    }
}
