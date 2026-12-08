package cl.opticas.api.clientes;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.clientes.dto.ClienteDto;
import cl.opticas.api.clientes.dto.SolicitudCliente;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.ordenes.ServicioOrdenes;
import cl.opticas.api.ordenes.dto.OrdenDto;
import cl.opticas.api.recetas.ServicioRecetas;
import cl.opticas.api.recetas.dto.RecetaDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/clientes")
public class ControladorClientes {

    private final ServicioClientes servicioClientes;
    private final ServicioRecetas servicioRecetas;
    private final ServicioOrdenes servicioOrdenes;
    private final ContextoOptica contextoOptica;

    public ControladorClientes(ServicioClientes servicioClientes,
                               ServicioRecetas servicioRecetas,
                               ServicioOrdenes servicioOrdenes,
                               ContextoOptica contextoOptica) {
        this.servicioClientes = servicioClientes;
        this.servicioRecetas = servicioRecetas;
        this.servicioOrdenes = servicioOrdenes;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public Pagina<ClienteDto> buscar(@RequestParam(required = false) String texto,
                                     @RequestParam(defaultValue = "0") int pagina,
                                     @RequestParam(defaultValue = "20") int tamano) {
        return servicioClientes.buscar(contextoOptica.opticaId(), texto, pagina, tamano);
    }

    @GetMapping("/rut/{rut}")
    public ClienteDto porRut(@PathVariable String rut) {
        return servicioClientes.porRut(contextoOptica.opticaId(), rut);
    }

    @GetMapping("/{id}")
    public ClienteDto obtener(@PathVariable Long id) {
        return servicioClientes.obtener(id, contextoOptica.opticaId());
    }

    @PostMapping
    public ClienteDto crear(@Valid @RequestBody SolicitudCliente solicitud) {
        return servicioClientes.crear(contextoOptica.opticaId(), solicitud);
    }

    @PutMapping("/{id}")
    public ClienteDto actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudCliente solicitud) {
        return servicioClientes.actualizar(id, contextoOptica.opticaId(), solicitud);
    }

    /** Recetas vigentes para precargar el meson con un clic. */
    @GetMapping("/{id}/recetas-vigentes")
    public List<RecetaDto> recetasVigentes(@PathVariable Long id) {
        return servicioRecetas.vigentesCliente(id, contextoOptica.opticaId());
    }

    @GetMapping("/{id}/historial")
    public HistorialCliente historial(@PathVariable Long id) {
        Long opticaId = contextoOptica.opticaId();
        servicioClientes.obtener(id, opticaId);
        List<RecetaDto> recetas = servicioRecetas.historialCliente(id, opticaId);
        List<OrdenDto> ordenes = servicioOrdenes.listar(opticaId, contextoOptica.sucursalId(),
                        null, null, org.springframework.data.domain.PageRequest.of(0, 50))
                .getContent().stream()
                .filter(orden -> orden.clienteId().equals(id))
                .toList();
        return new HistorialCliente(servicioClientes.obtener(id, opticaId), recetas, ordenes);
    }

    public record HistorialCliente(ClienteDto cliente, List<RecetaDto> recetas, List<OrdenDto> ordenes) {
    }
}
