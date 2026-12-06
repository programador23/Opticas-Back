package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.SolicitudReservaPublica;
import cl.opticas.api.opticas.ServicioOpticas;
import cl.opticas.api.sucursales.ServicioSucursales;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/publico/opticas/{slug}")
public class ControladorReservaPublica {
    private final ServicioProfesionales profesionales;
    private final ServicioAgenda agenda;
    private final ServicioOpticas opticas;
    private final ServicioSucursales sucursales;
    public ControladorReservaPublica(ServicioProfesionales profesionales, ServicioAgenda agenda,
                                     ServicioOpticas opticas, ServicioSucursales sucursales) {
        this.profesionales = profesionales;
        this.agenda = agenda;
        this.opticas = opticas;
        this.sucursales = sucursales;
    }
    @GetMapping("/reserva")
    public ServicioProfesionales.ReservaInfo info(@PathVariable String slug) {
        return profesionales.info(opticas.idDeSlugActivo(slug));
    }
    @GetMapping("/disponibilidad")
    public List<String> disponibilidad(@PathVariable String slug, @RequestParam Long profesionalId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return profesionales.disponibilidad(opticas.idDeSlugActivo(slug), profesionalId, fecha, true);
    }
    @PostMapping("/reservas")
    public ServicioAgenda.ReservaCreada reservar(@PathVariable String slug,
                                                @Valid @RequestBody SolicitudReservaPublica solicitud) {
        Long opticaId = opticas.idDeSlugActivo(slug);
        // La reserva publica no tiene sesion: se agenda en la casa matriz.
        Long sucursalId = sucursales.matriz(opticaId).getId();
        return agenda.reservar(opticaId, sucursalId, solicitud);
    }
}
