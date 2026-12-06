package cl.opticas.api.opticas;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.opticas.dto.OpticaDto;
import cl.opticas.api.opticas.dto.SolicitudActualizacionOptica;
import cl.opticas.api.opticas.dto.SolicitudOptica;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

/** Administracion de opticas (tenants). Exclusivo del administrador master. */
@RestController
@RequestMapping("/api/opticas")
public class ControladorOpticas {

    private final ServicioOpticas servicioOpticas;
    private final ServicioLogos servicioLogos;
    private final ContextoOptica contextoOptica;

    public ControladorOpticas(ServicioOpticas servicioOpticas, ServicioLogos servicioLogos,
                              ContextoOptica contextoOptica) {
        this.servicioOpticas = servicioOpticas;
        this.servicioLogos = servicioLogos;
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

    @PutMapping("/{id}")
    public OpticaDto actualizar(@PathVariable Long id,
                                @Valid @RequestBody SolicitudActualizacionOptica solicitud) {
        contextoOptica.exigirMaster();
        return servicioOpticas.actualizar(id, solicitud);
    }

    @PostMapping("/{id}/logo")
    public OpticaDto subirLogo(@PathVariable Long id, @RequestParam("archivo") MultipartFile archivo) {
        contextoOptica.exigirMaster();
        servicioLogos.guardar(id, archivo);
        return servicioOpticas.obtener(id);
    }

    @DeleteMapping("/{id}/logo")
    public OpticaDto quitarLogo(@PathVariable Long id) {
        contextoOptica.exigirMaster();
        servicioLogos.eliminar(id);
        return servicioOpticas.obtener(id);
    }

    /**
     * Elimina una optica y todos sus datos. Solo master.
     *
     * <p>Se rechaza si tiene registros clinicos: la ley exige conservar la
     * ficha clinica. En ese caso hay que desactivarla.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        contextoOptica.exigirMaster();
        servicioOpticas.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    /** Sirve el logo. Es publico porque la reserva lo muestra sin sesion. */
    @GetMapping("/{id}/logo")
    public ResponseEntity<byte[]> logo(@PathVariable Long id) {
        ServicioLogos.Logo logo = servicioLogos.logo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.tipo()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("ETag", "\"" + logo.hash() + "\"")
                .body(logo.contenido());
    }
}
