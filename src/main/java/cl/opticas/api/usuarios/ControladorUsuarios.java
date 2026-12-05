package cl.opticas.api.usuarios;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.usuarios.dto.SolicitudActualizacionUsuario;
import cl.opticas.api.usuarios.dto.SolicitudCambioPassword;
import cl.opticas.api.usuarios.dto.SolicitudUsuario;
import cl.opticas.api.usuarios.dto.UsuarioDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administracion de usuarios de una optica. El master gestiona cualquiera; el
 * administrador de la optica gestiona solo la suya.
 */
@RestController
@RequestMapping("/api/opticas/{opticaId}/usuarios")
public class ControladorUsuarios {

    private final ServicioUsuarios servicioUsuarios;
    private final ContextoOptica contextoOptica;

    public ControladorUsuarios(ServicioUsuarios servicioUsuarios, ContextoOptica contextoOptica) {
        this.servicioUsuarios = servicioUsuarios;
        this.contextoOptica = contextoOptica;
    }

    /**
     * El master puede operar sobre cualquier optica; el administrador solo
     * sobre la suya. Nunca se acepta el opticaId del cliente sin validarlo.
     */
    private void exigirGestion(Long opticaId) {
        if (contextoOptica.actual().esMaster()) {
            return;
        }
        contextoOptica.exigirAdmin();
        if (!opticaId.equals(contextoOptica.opticaId())) {
            throw ApiException.prohibido("Solo puede administrar los usuarios de su optica");
        }
    }

    @GetMapping
    public List<UsuarioDto> listar(@PathVariable Long opticaId) {
        exigirGestion(opticaId);
        return servicioUsuarios.listar(opticaId);
    }

    /** Cupo de usuarios del plan, para que el frontend muestre el contador. */
    @GetMapping("/limite")
    public ServicioUsuarios.LimiteUsuarios limite(@PathVariable Long opticaId) {
        exigirGestion(opticaId);
        return servicioUsuarios.limite(opticaId);
    }

    @PostMapping
    public UsuarioDto crear(@PathVariable Long opticaId,
                            @Valid @RequestBody SolicitudUsuario solicitud) {
        exigirGestion(opticaId);
        return servicioUsuarios.crear(opticaId, solicitud);
    }

    @PutMapping("/{id}")
    public UsuarioDto actualizar(@PathVariable Long opticaId, @PathVariable Long id,
                                 @Valid @RequestBody SolicitudActualizacionUsuario solicitud) {
        exigirGestion(opticaId);
        return servicioUsuarios.actualizar(id, opticaId, solicitud);
    }

    @PutMapping("/{id}/password")
    public UsuarioDto cambiarPassword(@PathVariable Long opticaId, @PathVariable Long id,
                                      @Valid @RequestBody SolicitudCambioPassword solicitud) {
        exigirGestion(opticaId);
        return servicioUsuarios.cambiarPassword(id, opticaId, solicitud);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long opticaId, @PathVariable Long id) {
        exigirGestion(opticaId);
        servicioUsuarios.eliminar(id, opticaId, contextoOptica.usuarioId());
        return ResponseEntity.noContent().build();
    }
}
