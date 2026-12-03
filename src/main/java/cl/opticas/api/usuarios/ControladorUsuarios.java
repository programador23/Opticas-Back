package cl.opticas.api.usuarios;

import cl.opticas.api.auth.ContextoOptica;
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

/** Administracion de usuarios de una optica. Exclusivo del administrador master. */
@RestController
@RequestMapping("/api/opticas/{opticaId}/usuarios")
public class ControladorUsuarios {

    private final ServicioUsuarios servicioUsuarios;
    private final ContextoOptica contextoOptica;

    public ControladorUsuarios(ServicioUsuarios servicioUsuarios, ContextoOptica contextoOptica) {
        this.servicioUsuarios = servicioUsuarios;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public List<UsuarioDto> listar(@PathVariable Long opticaId) {
        contextoOptica.exigirMaster();
        return servicioUsuarios.listar(opticaId);
    }

    @PostMapping
    public UsuarioDto crear(@PathVariable Long opticaId,
                            @Valid @RequestBody SolicitudUsuario solicitud) {
        contextoOptica.exigirMaster();
        return servicioUsuarios.crear(opticaId, solicitud);
    }

    @PutMapping("/{id}")
    public UsuarioDto actualizar(@PathVariable Long opticaId, @PathVariable Long id,
                                 @Valid @RequestBody SolicitudActualizacionUsuario solicitud) {
        contextoOptica.exigirMaster();
        return servicioUsuarios.actualizar(id, opticaId, solicitud);
    }

    @PutMapping("/{id}/password")
    public UsuarioDto cambiarPassword(@PathVariable Long opticaId, @PathVariable Long id,
                                      @Valid @RequestBody SolicitudCambioPassword solicitud) {
        contextoOptica.exigirMaster();
        return servicioUsuarios.cambiarPassword(id, opticaId, solicitud);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long opticaId, @PathVariable Long id) {
        contextoOptica.exigirMaster();
        servicioUsuarios.eliminar(id, opticaId, contextoOptica.usuarioId());
        return ResponseEntity.noContent().build();
    }
}
