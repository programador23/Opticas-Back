package cl.opticas.api.suscripciones;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.suscripciones.dto.PromocionDto;
import cl.opticas.api.suscripciones.dto.SolicitudPromocion;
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

/** Administracion de promociones y ofertas. Exclusivo del administrador master. */
@RestController
@RequestMapping("/api/promociones")
public class ControladorPromociones {

    private final ServicioPromociones servicioPromociones;
    private final ContextoOptica contextoOptica;

    public ControladorPromociones(ServicioPromociones servicioPromociones,
                                  ContextoOptica contextoOptica) {
        this.servicioPromociones = servicioPromociones;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public List<PromocionDto> listar() {
        contextoOptica.exigirMaster();
        return servicioPromociones.listar();
    }

    @PostMapping
    public PromocionDto crear(@Valid @RequestBody SolicitudPromocion solicitud) {
        contextoOptica.exigirMaster();
        return servicioPromociones.crear(solicitud);
    }

    @PutMapping("/{id}")
    public PromocionDto actualizar(@PathVariable Long id,
                                   @Valid @RequestBody SolicitudPromocion solicitud) {
        contextoOptica.exigirMaster();
        return servicioPromociones.actualizar(id, solicitud);
    }

    /** Desactiva la promocion. No se borra: queda el rastro de lo aplicado. */
    @DeleteMapping("/{id}")
    public PromocionDto desactivar(@PathVariable Long id) {
        contextoOptica.exigirMaster();
        return servicioPromociones.desactivar(id);
    }
}
