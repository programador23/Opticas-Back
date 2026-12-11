package cl.opticas.api.busqueda;

import cl.opticas.api.auth.ContextoOptica;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.recetas.Receta;
import cl.opticas.api.recetas.RecetaRepositorio;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Busqueda global del header: un solo campo encuentra clientes, ordenes y
 * recetas de la optica activa.
 *
 * <p>Devuelve como maximo 5 resultados por tipo para que el desplegable no se
 * desborde. El frontend navega al recurso elegido.
 */
@RestController
@RequestMapping("/api/buscar")
public class ControladorBusqueda {

    private static final int LIMITE_POR_TIPO = 5;

    private final ClienteRepositorio clienteRepositorio;
    private final OrdenRepositorio ordenRepositorio;
    private final RecetaRepositorio recetaRepositorio;
    private final ContextoOptica contextoOptica;

    public ControladorBusqueda(ClienteRepositorio clienteRepositorio,
                               OrdenRepositorio ordenRepositorio,
                               RecetaRepositorio recetaRepositorio,
                               ContextoOptica contextoOptica) {
        this.clienteRepositorio = clienteRepositorio;
        this.ordenRepositorio = ordenRepositorio;
        this.recetaRepositorio = recetaRepositorio;
        this.contextoOptica = contextoOptica;
    }

    @GetMapping
    public ResultadoBusqueda buscar(@RequestParam String texto) {
        Long opticaId = contextoOptica.opticaId();
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.length() < 2) {
            return ResultadoBusqueda.vacio();
        }

        var limite = PageRequest.of(0, LIMITE_POR_TIPO);

        List<Cliente> clientes = clienteRepositorio
                .buscarParaGlobal(opticaId, limpio, limite);
        List<Orden> ordenes = ordenRepositorio
                .buscarParaGlobal(opticaId, limpio, limite);
        List<Receta> recetas = recetaRepositorio
                .buscarParaGlobal(opticaId, limpio, limite);

        return new ResultadoBusqueda(
                clientes.stream().map(ItemBusqueda::deCliente).toList(),
                ordenes.stream().map(ItemBusqueda::deOrden).toList(),
                recetas.stream().map(ItemBusqueda::deReceta).toList()
        );
    }

    /** Un resultado de la busqueda global. */
    public record ItemBusqueda(
            String tipo,
            Long id,
            String titulo,
            String detalle,
            String ruta
    ) {
        static ItemBusqueda deCliente(Cliente cliente) {
            return new ItemBusqueda(
                    "CLIENTE",
                    cliente.getId(),
                    cliente.getNombreCompleto(),
                    cliente.getRut(),
                    "/ventas?texto=" + url(cliente.getRut())
            );
        }

        static ItemBusqueda deOrden(Orden orden) {
            return new ItemBusqueda(
                    "ORDEN",
                    orden.getId(),
                    "Orden #" + orden.getNumeroOrden(),
                    orden.getEstado().name(),
                    // La orden se abre en el tablero de taller, que es donde se
                    // ve su estado de produccion y su saldo.
                    "/taller?orden=" + orden.getId()
            );
        }

        static ItemBusqueda deReceta(Receta receta) {
            return new ItemBusqueda(
                    "RECETA",
                    receta.getId(),
                    "Receta folio " + (receta.getFolioLibro() == null ? "—" : receta.getFolioLibro()),
                    receta.getEstado(),
                    "/libro-recetas?texto=" + url(receta.getFolioLibro())
            );
        }

        /** Codifica un valor para usarlo como parametro de consulta. */
        private static String url(Object valor) {
            return java.net.URLEncoder.encode(
                    valor == null ? "" : String.valueOf(valor),
                    java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    public record ResultadoBusqueda(
            List<ItemBusqueda> clientes,
            List<ItemBusqueda> ordenes,
            List<ItemBusqueda> recetas
    ) {
        static ResultadoBusqueda vacio() {
            return new ResultadoBusqueda(List.of(), List.of(), List.of());
        }
    }
}
