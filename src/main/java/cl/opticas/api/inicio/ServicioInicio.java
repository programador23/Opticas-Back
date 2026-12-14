package cl.opticas.api.inicio;

import cl.opticas.api.agenda.Cita;
import cl.opticas.api.agenda.CitaRepositorio;
import cl.opticas.api.caja.ServicioCaja;
import cl.opticas.api.caja.dto.ResumenCajaDto;
import cl.opticas.api.clientes.Cliente;
import cl.opticas.api.clientes.ClienteRepositorio;
import cl.opticas.api.comun.EstadoOrden;
import cl.opticas.api.ordenes.Orden;
import cl.opticas.api.ordenes.OrdenRepositorio;
import cl.opticas.api.productos.ProductoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Arma el resumen del dia para la pantalla de inicio.
 *
 * <p>Reutiliza los servicios existentes en vez de duplicar consultas: la caja
 * ya sabe sumar pagos por medio y los repositorios ya tienen las consultas de
 * saldo y stock.
 */
@Service
public class ServicioInicio {

    private static final int MAXIMO_LISTA = 5;

    private final ServicioCaja servicioCaja;
    private final OrdenRepositorio ordenRepositorio;
    private final ClienteRepositorio clienteRepositorio;
    private final CitaRepositorio citaRepositorio;
    private final ProductoRepositorio productoRepositorio;

    public ServicioInicio(ServicioCaja servicioCaja,
                          OrdenRepositorio ordenRepositorio,
                          ClienteRepositorio clienteRepositorio,
                          CitaRepositorio citaRepositorio,
                          ProductoRepositorio productoRepositorio) {
        this.servicioCaja = servicioCaja;
        this.ordenRepositorio = ordenRepositorio;
        this.clienteRepositorio = clienteRepositorio;
        this.citaRepositorio = citaRepositorio;
        this.productoRepositorio = productoRepositorio;
    }

    @Transactional(readOnly = true)
    public InicioDto resumen(Long opticaId, Long sucursalId) {
        LocalDate hoy = LocalDate.now();

        ResumenCajaDto caja = servicioCaja.resumen(opticaId, sucursalId, hoy, hoy);
        List<Orden> activas = ordenRepositorio.activas(opticaId, sucursalId);

        Map<Long, Cliente> clientes = clienteRepositorio.findAllById(
                        activas.stream().map(Orden::getClienteId)
                                .filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Cliente::getId, Function.identity()));

        List<Orden> atrasadas = activas.stream()
                .filter(orden -> orden.getFechaPrometida() != null
                        && orden.getFechaPrometida().isBefore(hoy)
                        && orden.getEstado() != EstadoOrden.COTIZACION)
                .sorted(Comparator.comparing(Orden::getFechaPrometida))
                .toList();

        List<Orden> listas = activas.stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.LISTO_PARA_ENTREGA)
                .toList();

        List<Orden> conSaldo = activas.stream()
                .filter(orden -> orden.getEstado() != EstadoOrden.COTIZACION)
                .filter(orden -> saldoDe(orden) > 0)
                .toList();

        long porCobrar = conSaldo.stream().mapToLong(this::saldoDe).sum();
        int cotizaciones = (int) activas.stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.COTIZACION)
                .count();

        List<Cita> citas = citaRepositorio.delRango(opticaId, sucursalId,
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());

        return new InicioDto(
                hoy,
                caja.totalDiaClp(),
                caja.totalEfectivoClp(),
                caja.totalTarjetaClp(),
                caja.totalTransferenciaClp(),
                caja.cantidadPagos(),
                porCobrar,
                conSaldo.size(),
                atrasadas.size(),
                cotizaciones,
                citas.size(),
                productoRepositorio.conStockBajo(opticaId, sucursalId).size(),
                atrasadas.stream().limit(MAXIMO_LISTA)
                        .map(orden -> aResumen(orden, clientes, hoy)).toList(),
                listas.stream().limit(MAXIMO_LISTA)
                        .map(orden -> aResumen(orden, clientes, hoy)).toList(),
                citas.stream().limit(MAXIMO_LISTA).map(this::aCita).toList()
        );
    }

    private long saldoDe(Orden orden) {
        return orden.getTotalClp() - ordenRepositorio.totalPagado(orden.getId());
    }

    private InicioDto.OrdenResumen aResumen(Orden orden, Map<Long, Cliente> clientes, LocalDate hoy) {
        Cliente cliente = orden.getClienteId() == null ? null : clientes.get(orden.getClienteId());
        int atraso = orden.getFechaPrometida() == null
                ? 0
                : (int) Math.max(0, ChronoUnit.DAYS.between(orden.getFechaPrometida(), hoy));
        return new InicioDto.OrdenResumen(
                orden.getId(),
                orden.getNumeroOrden(),
                orden.getClienteId() == null
                        ? "Consumidor final"
                        : cliente == null ? "Cliente eliminado" : cliente.getNombreCompleto(),
                orden.getEstado().name(),
                saldoDe(orden),
                orden.getFechaPrometida(),
                atraso
        );
    }

    private InicioDto.CitaResumen aCita(Cita cita) {
        LocalDateTime inicio = cita.getInicio();
        return new InicioDto.CitaResumen(
                cita.getId(),
                inicio == null ? "" : String.format("%02d:%02d", inicio.getHour(), inicio.getMinute()),
                cita.getPacienteNombre(),
                cita.getProfesionalNombre(),
                cita.getEstado().name()
        );
    }
}
