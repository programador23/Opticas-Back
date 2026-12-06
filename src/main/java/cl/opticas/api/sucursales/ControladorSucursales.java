package cl.opticas.api.sucursales;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.sucursales.dto.SolicitudSucursal;
import cl.opticas.api.sucursales.dto.SucursalDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Sucursales de una optica. El master puede operar sobre cualquiera; el
 * administrador solo sobre la suya.
 */
@RestController
@RequestMapping("/api/opticas/{opticaId}/sucursales")
public class ControladorSucursales {

    private final ServicioSucursales servicioSucursales;
    private final ContextoOptica contextoOptica;

    public ControladorSucursales(ServicioSucursales servicioSucursales,
                                 ContextoOptica contextoOptica) {
        this.servicioSucursales = servicioSucursales;
        this.contextoOptica = contextoOptica;
    }

    /** El master puede operar sobre cualquier optica; el admin solo sobre la suya. */
    private void exigirGestion(Long opticaId) {
        if (contextoOptica.actual().esMaster()) {
            return;
        }
        contextoOptica.exigirAdmin();
        if (!opticaId.equals(contextoOptica.opticaId())) {
            throw cl.opticas.api.comun.ApiException.prohibido(
                    "Solo puede administrar las sucursales de su optica");
        }
    }

    @GetMapping
    public List<SucursalDto> listar(@PathVariable Long opticaId,
                                    @RequestParam(defaultValue = "false") boolean soloActivas) {
        exigirGestion(opticaId);
        return soloActivas
                ? servicioSucursales.listarActivas(opticaId)
                : servicioSucursales.listar(opticaId);
    }

    @GetMapping("/{id}")
    public SucursalDto obtener(@PathVariable Long opticaId, @PathVariable Long id) {
        exigirGestion(opticaId);
        return servicioSucursales.obtener(id, opticaId);
    }

    @PostMapping
    public SucursalDto crear(@PathVariable Long opticaId,
                             @Valid @RequestBody SolicitudSucursal solicitud) {
        exigirGestion(opticaId);
        return servicioSucursales.crear(opticaId, solicitud);
    }

    @PutMapping("/{id}")
    public SucursalDto actualizar(@PathVariable Long opticaId, @PathVariable Long id,
                                  @Valid @RequestBody SolicitudSucursal solicitud) {
        exigirGestion(opticaId);
        return servicioSucursales.actualizar(id, opticaId, solicitud);
    }

    @PutMapping("/{id}/estado")
    public SucursalDto cambiarEstado(@PathVariable Long opticaId, @PathVariable Long id,
                                     @RequestParam boolean activa) {
        exigirGestion(opticaId);
        return servicioSucursales.cambiarEstado(id, opticaId, activa);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long opticaId, @PathVariable Long id) {
        exigirGestion(opticaId);
        servicioSucursales.eliminar(id, opticaId);
        return ResponseEntity.noContent().build();
    }
}
