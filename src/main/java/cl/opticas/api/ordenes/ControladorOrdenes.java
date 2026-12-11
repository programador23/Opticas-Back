package cl.opticas.api.ordenes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.ordenes.dto.OrdenDto;
import cl.opticas.api.ordenes.dto.SolicitudOrden;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ordenes")
public class ControladorOrdenes {

    private final ServicioOrdenes servicioOrdenes;
    private final ContextoOptica contextoOptica;

    public ControladorOrdenes(ServicioOrdenes servicioOrdenes, ContextoOptica contextoOptica) {
        this.servicioOrdenes = servicioOrdenes;
        this.contextoOptica = contextoOptica;
    }

    @PostMapping("/cotizacion")
    public OrdenDto cotizar(@Valid @RequestBody SolicitudOrden solicitud) {
        return servicioOrdenes.cotizar(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                contextoOptica.usuarioId(), solicitud);
    }

    @PostMapping("/confirmar")
    public OrdenDto confirmar(@Valid @RequestBody SolicitudOrden solicitud) {
        return servicioOrdenes.confirmar(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                contextoOptica.usuarioId(), solicitud);
    }

    @GetMapping
    public Pagina<OrdenDto> listar(@RequestParam(required = false) EstadoOrden estado,
                                   @RequestParam(required = false) String texto,
                                   @RequestParam(defaultValue = "0") int pagina,
                                   @RequestParam(defaultValue = "20") int tamano) {
        Pageable pageable = PageRequest.of(pagina, tamano, Sort.by(Sort.Direction.DESC, "id"));
        return Pagina.de(servicioOrdenes.listar(contextoOptica.opticaId(),
                contextoOptica.sucursalId(), estado, texto, pageable));
    }

    @GetMapping("/tablero")
    public List<OrdenDto> tablero() {
        return servicioOrdenes.tablero(contextoOptica.opticaId(), contextoOptica.sucursalId());
    }

    /**
     * Ventas y abonos: historico de ordenes confirmadas con su estado de pago.
     *
     * @param soloConSaldo deja solo las que aun esperan pago (vista de cobranza)
     */
    @GetMapping("/ventas")
    public Pagina<OrdenDto> ventas(@RequestParam(required = false) String texto,
                                   @RequestParam(defaultValue = "false") boolean soloConSaldo,
                                   @RequestParam(defaultValue = "0") int pagina,
                                   @RequestParam(defaultValue = "20") int tamano) {
        Pageable pageable = PageRequest.of(pagina, tamano);
        return Pagina.de(servicioOrdenes.ventas(contextoOptica.opticaId(),
                contextoOptica.sucursalId(), texto, soloConSaldo, pageable));
    }

    @GetMapping("/{id}")
    public OrdenDto obtener(@PathVariable Long id) {
        return servicioOrdenes.obtener(id, contextoOptica.opticaId());
    }

    @PatchMapping("/{id}/estado")
    public OrdenDto cambiarEstado(@PathVariable Long id, @RequestBody CambioEstado solicitud) {
        return servicioOrdenes.cambiarEstado(id, contextoOptica.opticaId(), solicitud.estado());
    }

    @PostMapping("/{id}/pagos")
    public OrdenDto registrarPago(@PathVariable Long id,
                                  @Valid @RequestBody SolicitudOrden.PagoSolicitud solicitud) {
        return servicioOrdenes.registrarPago(id, contextoOptica.opticaId(),
                contextoOptica.usuarioId(), solicitud);
    }

    public record CambioEstado(EstadoOrden estado) {
    }
}
