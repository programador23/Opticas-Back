package cl.opticas.api.productos;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.productos.dto.ProductoDto;
import cl.opticas.api.productos.dto.SolicitudProducto;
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
@RequestMapping("/api/productos")
public class ControladorProductos {

    private final ServicioProductos servicioProductos;
    private final ContextoOptica contextoOptica;

    public ControladorProductos(ServicioProductos servicioProductos, ContextoOptica contextoOptica) {
        this.servicioProductos = servicioProductos;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public Pagina<ProductoDto> buscar(@RequestParam(required = false) String tipo,
                                      @RequestParam(required = false) String texto,
                                      @RequestParam(defaultValue = "0") int pagina,
                                      @RequestParam(defaultValue = "20") int tamano) {
        return servicioProductos.buscar(contextoOptica.opticaId(), contextoOptica.sucursalId(),
                tipo, texto, pagina, tamano);
    }

    /** Listado para selectores del meson (solo activos y del tipo pedido). */
    @GetMapping("/disponibles")
    public List<ProductoDto> disponibles(@RequestParam String tipo) {
        return servicioProductos.disponibles(contextoOptica.opticaId(),
                contextoOptica.sucursalId(), tipo);
    }

    @GetMapping("/stock-bajo")
    public List<ProductoDto> stockBajo() {
        return servicioProductos.conStockBajo(contextoOptica.opticaId(),
                contextoOptica.sucursalId());
    }

    @GetMapping("/{id}")
    public ProductoDto obtener(@PathVariable Long id) {
        return servicioProductos.obtener(id, contextoOptica.opticaId());
    }

    @PostMapping
    public ProductoDto crear(@Valid @RequestBody SolicitudProducto solicitud) {
        contextoOptica.exigirAdmin();
        return servicioProductos.crear(contextoOptica.opticaId(), contextoOptica.sucursalId(), solicitud);
    }

    @PutMapping("/{id}")
    public ProductoDto actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudProducto solicitud) {
        contextoOptica.exigirAdmin();
        return servicioProductos.actualizar(id, contextoOptica.opticaId(), solicitud);
    }
}
